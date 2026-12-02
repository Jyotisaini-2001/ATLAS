package com.atlas.rfp;

import com.atlas.common.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "rfp_questions", indexes = @Index(name = "idx_question_project", columnList = "project_id"))
public class RfpQuestion extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    RfpProject project;
    @Column(nullable = false, length = 200) String section;
    @Column(nullable = false, length = 10000) String questionText;
    @Column(nullable = false) int displayOrder;

    public RfpProject getProject() { return project; }
    public String getSection() { return section; }
    public String getQuestionText() { return questionText; }
}
