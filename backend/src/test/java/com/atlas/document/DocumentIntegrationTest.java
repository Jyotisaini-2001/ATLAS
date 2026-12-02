package com.atlas.document;

import com.atlas.auth.UserAccountRepository;
import com.atlas.organization.*;
import com.atlas.support.AuthSupport;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import com.fasterxml.jackson.databind.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL}", "spring.datasource.username=${TEST_DB_USERNAME}",
    "spring.datasource.password=${TEST_DB_PASSWORD}",
    "atlas.admin-email=" + AuthSupport.ADMIN_EMAIL,
    "atlas.admin-password=" + AuthSupport.ADMIN_PASSWORD
})
@AutoConfigureMockMvc @Transactional
class DocumentIntegrationTest {
    private static final Path STORAGE;
    static {
        try { STORAGE = Files.createTempDirectory("atlas-document-tests-"); }
        catch (java.io.IOException exception) { throw new java.io.UncheckedIOException(exception); }
    }
    @DynamicPropertySource static void storage(DynamicPropertyRegistry registry) {
        registry.add("atlas.document-storage-path", STORAGE::toString);
    }
    @AfterAll static void cleanStorage() throws Exception {
        try (var files = Files.list(STORAGE)) {
            assertEquals(0, files.count(), "Files must be cleaned up after database rollback");
        }
        Files.delete(STORAGE);
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired DocumentRepository documents;
    @Autowired OrganizationRepository organizations;
    @Autowired UserAccountRepository users;
    RequestPostProcessor auth;

    @BeforeEach void authenticate() {
        auth = AuthSupport.asAdmin(users);
    }

    private MockMultipartFile metadata(String title) throws Exception {
        return new MockMultipartFile("metadata", "metadata.json", "application/json", json.writeValueAsBytes(Map.of(
            "title", title, "category", "Security", "description", "A source for reviewed knowledge",
            "tags", List.of(" source ", "SOURCE", "policy"))));
    }
    private JsonNode upload(String name, String text, String title) throws Exception {
        var response = mvc.perform(multipart("/api/documents")
            .file(new MockMultipartFile("file", name, "application/octet-stream", text.getBytes(StandardCharsets.UTF_8)))
            .file(metadata(title)).with(auth)).andExpect(status().isCreated()).andReturn().getResponse();
        var result = json.readTree(response.getContentAsString());
        assertEquals("/api/documents/" + result.get("id").asText(), response.getHeader("Location"));
        assertFalse(result.has("storageKey"));
        assertFalse(result.has("organization"));
        return result;
    }

    @Test void uploadDownloadMetadataArchiveAndRestore() throws Exception {
        var uploaded = upload("policy.md", "# Policy\nReview source evidence before reuse.", "Policy");
        String id = uploaded.get("id").asText();
        assertEquals("TEXT_READY", uploaded.get("textStatus").asText());
        assertEquals(2, uploaded.get("tags").size());
        mvc.perform(get("/api/documents/" + id).with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.extractedText").value("# Policy\nReview source evidence before reuse."));
        mvc.perform(get("/api/documents/" + id + "/download").with(auth)).andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Content-Type", "application/octet-stream"))
            .andExpect(content().bytes("# Policy\nReview source evidence before reuse.".getBytes(StandardCharsets.UTF_8)));
        mvc.perform(put("/api/documents/" + id).contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"Edited policy\",\"category\":\"Compliance\",\"description\":\"Updated\",\"tags\":[\"audit\"]}").with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.category").value("Compliance"));
        mvc.perform(delete("/api/documents/" + id).with(auth)).andExpect(status().isNoContent());
        mvc.perform(get("/api/documents").param("search", "Edited policy").with(auth)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/documents").param("archived", "true").param("search", "Edited policy").with(auth))
            .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/documents/" + id + "/download").with(auth)).andExpect(status().isOk());
        mvc.perform(post("/api/documents/" + id + "/restore").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(false));
    }

    @Test void reviewedImportStartsDraftAndKeepsSourceThroughArchiveAndEdits() throws Exception {
        String id = upload("policy.txt", "Review the source first.", "Import policy").get("id").asText();
        String input = """
            {"title":"Reviewed policy","content":"Review the source first.","category":"Security",
             "status":"DRAFT","tags":["review"],"sourceReference":"policy.txt","reviewDate":null}
            """;
        var result = mvc.perform(post("/api/documents/" + id + "/knowledge")
            .contentType(MediaType.APPLICATION_JSON).content(input).with(auth)).andExpect(status().isCreated())
            .andExpect(jsonPath("$.sourceType").value("DOCUMENT"))
            .andExpect(jsonPath("$.sourceDocumentId").value(id)).andExpect(jsonPath("$.sourceFileName").value("policy.txt"))
            .andReturn().getResponse().getContentAsString();
        String entryId = json.readTree(result).get("id").asText();
        mvc.perform(put("/api/knowledge/" + entryId).contentType(MediaType.APPLICATION_JSON).content(input).with(auth))
            .andExpect(jsonPath("$.sourceDocumentId").value(id));
        mvc.perform(post("/api/documents/" + id + "/knowledge").contentType(MediaType.APPLICATION_JSON)
            .content(input.replace("DRAFT", "APPROVED")).with(auth)).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/documents/" + id).with(auth)).andExpect(status().isNoContent());
        mvc.perform(get("/api/knowledge/" + entryId).with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.sourceFileName").value("policy.txt"));
        mvc.perform(post("/api/documents/" + id + "/knowledge").contentType(MediaType.APPLICATION_JSON).content(input).with(auth))
            .andExpect(status().isConflict());
    }

    @Test void limitsAndTextValidationAreEnforced() throws Exception {
        for (String name : List.of("script.exe", "../../policy.txt", "file\r\nname.txt")) {
            mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", name, "text/plain", "Text".getBytes()))
                .file(metadata("Invalid")).with(auth)).andExpect(status().is4xxClientError());
        }
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]))
            .file(metadata("Empty")).with(auth)).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "binary.txt", "text/plain", new byte[]{0}))
            .file(metadata("Binary")).with(auth)).andExpect(status().isUnprocessableEntity());
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "bad.txt", "text/plain", new byte[]{(byte)0xff}))
            .file(metadata("Bad encoding")).with(auth)).andExpect(status().isUnprocessableEntity());
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "large.txt", "text/plain", new byte[10 * 1024 * 1024 + 1]))
            .file(metadata("Too large")).with(auth)).andExpect(status().isPayloadTooLarge());
        mvc.perform(multipart("/api/documents").file(metadata("Missing file")).with(auth)).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "a.txt", "text/plain", "Text".getBytes()))
            .file(metadata(" ")).with(auth)).andExpect(status().isBadRequest());
    }

    @Test void previewTruncationIsExplicitAndOriginalDownloadIsComplete() throws Exception {
        String content = "a".repeat(50001);
        String id = upload("long.txt", content, "Long source").get("id").asText();
        var detail = mvc.perform(get("/api/documents/" + id).with(auth)).andExpect(jsonPath("$.document.textTruncated").value(true))
            .andReturn().getResponse().getContentAsString();
        assertEquals(50000, json.readTree(detail).get("extractedText").asText().length());
        mvc.perform(get("/api/documents/" + id + "/download").with(auth)).andExpect(content().bytes(content.getBytes()));
    }

    @Test void malformedPdfIsKeptWithoutClaimingTextExtraction() throws Exception {
        String id = upload("reference.pdf", "%PDF-1.4\n%%EOF", "Reference PDF").get("id").asText();
        mvc.perform(get("/api/documents/" + id).with(auth)).andExpect(jsonPath("$.document.textStatus").value("FAILED"))
            .andExpect(jsonPath("$.document.extractionMessage").isNotEmpty())
            .andExpect(jsonPath("$.extractedText").isEmpty());
        mvc.perform(post("/api/documents/" + id + "/knowledge").contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"Import\",\"content\":\"Claim\",\"category\":\"General\",\"status\":\"DRAFT\",\"tags\":[]}").with(auth))
            .andExpect(status().isUnprocessableEntity());
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "fake.pdf", "application/pdf", "Not PDF".getBytes()))
            .file(metadata("Fake PDF")).with(auth)).andExpect(status().isUnprocessableEntity());
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "fake.docx", "application/octet-stream", "Not ZIP".getBytes()))
            .file(metadata("Fake DOCX")).with(auth)).andExpect(status().isUnprocessableEntity());
    }

    @Test void organizationScopeAndListPaginationArePreserved() throws Exception {
        String unique = UUID.randomUUID().toString();
        upload("a.txt", "First", unique + " A"); upload("b.txt", "Second", unique + " B");
        mvc.perform(get("/api/documents").param("search", unique).param("format", "TXT").param("category", "security")
            .param("sort", "title").param("size", "1").param("page", "1").with(auth))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].title").value(unique + " B"));
        var other = new Document(); other.organization = organizations.saveAndFlush(new Organization("Other " + unique));
        other.title = "Private " + unique; other.fileName = "private.txt"; other.storageKey = UUID.randomUUID() + ".bin";
        other.format = "TXT"; other.category = "Other";
        var id = documents.saveAndFlush(other).getId();
        mvc.perform(get("/api/documents/" + id).with(auth)).andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/" + id + "/download").with(auth)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/documents/" + id).with(auth)).andExpect(status().isNotFound());
        mvc.perform(post("/api/documents/" + id + "/restore").with(auth)).andExpect(status().isNotFound());
        mvc.perform(get("/api/documents").param("search", "Private " + unique).with(auth)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/documents").param("page", "-1").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/documents").param("size", "101").with(auth)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/documents").param("sort", "storageKey").with(auth)).andExpect(status().isBadRequest());
    }

    @Test void officeContainersRoundTripWithAccurateExtractionStatus() throws Exception {
        for (String extension : List.of("docx", "xlsx")) {
            var bytes = new java.io.ByteArrayOutputStream();
            try (var zip = new java.util.zip.ZipOutputStream(bytes)) {
                zip.putNextEntry(new java.util.zip.ZipEntry("[Content_Types].xml"));
                zip.write("<Types/>".getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
                zip.putNextEntry(new java.util.zip.ZipEntry(extension.equals("docx") ? "word/document.xml" : "xl/workbook.xml"));
                zip.write("<test/>".getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
            }
            byte[] original = bytes.toByteArray();
            var response = mvc.perform(multipart("/api/documents")
                .file(new MockMultipartFile("file", "office." + extension, "application/octet-stream", original))
                .file(metadata("Office source")).with(auth)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.textStatus").value(extension.equals("docx") ? "FAILED" : "STORED"))
                .andReturn().getResponse().getContentAsString();
            String id = json.readTree(response).get("id").asText();
            mvc.perform(get("/api/documents/" + id + "/download").with(auth)).andExpect(content().bytes(original));
        }
    }

    @Test void pdfAndDocxUploadsExtractAndImportAsDraftKnowledge() throws Exception {
        for (String format : List.of("pdf", "docx")) {
            byte[] bytes = format.equals("pdf") ? ExtractionFixtures.pdf("Source guidance", 2, false)
                : ExtractionFixtures.docx("Source guidance", true);
            var response = mvc.perform(multipart("/api/documents")
                .file(new MockMultipartFile("file", "guidance." + format, "application/octet-stream", bytes))
                .file(metadata("Guidance source")).with(auth)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.textStatus").value("TEXT_READY")).andReturn().getResponse().getContentAsString();
            String id = json.readTree(response).get("id").asText();
            var detail = mvc.perform(get("/api/documents/" + id).with(auth)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
            assertTrue(json.readTree(detail).get("extractedText").asText().contains("Source guidance"));
            mvc.perform(post("/api/documents/" + id + "/knowledge").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("title", "Reviewed source", "content", "Source guidance",
                    "category", "Security", "status", "DRAFT", "tags", List.of()))).with(auth))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sourceDocumentId").value(id))
                .andExpect(jsonPath("$.status").value("DRAFT"));
            mvc.perform(get("/api/documents/" + id + "/download").with(auth)).andExpect(content().bytes(bytes));
        }
    }

    @Test void legacyStoredDocumentCanBeExtractedAndArchivedDocumentsAreProtected() throws Exception {
        String id = upload("legacy.pdf", "%PDF-1.4\n%%EOF", "Legacy PDF").get("id").asText();
        var entity = documents.findById(UUID.fromString(id)).orElseThrow();
        entity.extractionStatus = null; entity.extractionMessage = null;
        documents.saveAndFlush(entity);
        mvc.perform(get("/api/documents/" + id).with(auth)).andExpect(jsonPath("$.document.textStatus").value("STORED"));
        // Replace only the test fixture's bytes to simulate a pre-feature stored PDF.
        byte[] original = ExtractionFixtures.pdf("Existing upload text", 1, false);
        Files.write(STORAGE.resolve(entity.storageKey), original);
        entity.sizeBytes = original.length; documents.saveAndFlush(entity);
        mvc.perform(post("/api/documents/" + id + "/extract").with(auth)).andExpect(status().isOk())
            .andExpect(jsonPath("$.document.textStatus").value("TEXT_READY"));
        mvc.perform(delete("/api/documents/" + id).with(auth)).andExpect(status().isNoContent());
        mvc.perform(post("/api/documents/" + id + "/extract").with(auth)).andExpect(status().isConflict());
        mvc.perform(post("/api/documents/" + UUID.randomUUID() + "/extract").with(auth)).andExpect(status().isNotFound());
        var other = new Document(); other.organization = organizations.saveAndFlush(new Organization("Other extraction " + UUID.randomUUID()));
        other.title = "Private"; other.fileName = "private.pdf"; other.storageKey = UUID.randomUUID() + ".bin";
        other.format = "PDF"; other.category = "Private";
        mvc.perform(post("/api/documents/" + documents.saveAndFlush(other).getId() + "/extract").with(auth))
            .andExpect(status().isNotFound());
    }
}
