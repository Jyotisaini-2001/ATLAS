import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Layout } from '../components/Layout';
import { ProjectList } from '../features/rfps/ProjectList';
import { ProjectDetail } from '../features/rfps/ProjectDetail';
import { KnowledgeLibrary } from '../features/knowledge/KnowledgeLibrary';
import { KnowledgeDetail } from '../features/knowledge/KnowledgeDetail';
import { Documents } from '../features/documents/Documents';
import { DocumentDetail } from '../features/documents/DocumentDetail';
import { Dashboard } from '../features/dashboard/Dashboard';
import { Login } from '../features/auth/Login';
import { Register } from '../features/auth/Register';
import { RequireAuth } from '../features/auth/RequireAuth';
import { ReviewQueue } from '../features/reviews/ReviewQueue';
import '../styles/index.css';

const client = new QueryClient({ defaultOptions: { queries: { retry: 1, staleTime: 10000 } } });
ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode><QueryClientProvider client={client}><BrowserRouter><Routes>
    <Route path="/login" element={<Login />} />
    <Route path="/register" element={<Register />} />
    <Route element={<RequireAuth />}>
      <Route element={<Layout />}>
        <Route index element={<Navigate to="/dashboard" replace />} />
        <Route path="dashboard" element={<Dashboard />} />
        <Route path="rfps" element={<ProjectList />} />
        <Route path="rfps/:id" element={<ProjectDetail />} />
        <Route path="reviews" element={<ReviewQueue />} />
        <Route path="knowledge" element={<KnowledgeLibrary />} />
        <Route path="knowledge/:id" element={<KnowledgeDetail />} />
        <Route path="documents" element={<Documents />} />
        <Route path="documents/:id" element={<DocumentDetail />} />
        <Route path="*" element={<div className="empty"><h1>Page not found</h1><a href="/rfps">Back to projects</a></div>} />
      </Route>
    </Route>
  </Routes></BrowserRouter></QueryClientProvider></React.StrictMode>,
);
