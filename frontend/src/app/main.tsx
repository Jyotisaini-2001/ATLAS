import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Layout } from '../components/Layout';
import { ProjectList } from '../features/rfps/ProjectList';
import { ProjectDetail } from '../features/rfps/ProjectDetail';
import '../styles/index.css';

const client = new QueryClient({ defaultOptions: { queries: { retry: 1, staleTime: 10000 } } });
ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode><QueryClientProvider client={client}><BrowserRouter><Routes>
    <Route element={<Layout />}>
      <Route index element={<Navigate to="/rfps" replace />} />
      <Route path="rfps" element={<ProjectList />} />
      <Route path="rfps/:id" element={<ProjectDetail />} />
      <Route path="*" element={<div className="empty"><h1>Page not found</h1><a href="/rfps">Back to projects</a></div>} />
    </Route>
  </Routes></BrowserRouter></QueryClientProvider></React.StrictMode>,
);
