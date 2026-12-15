import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './context/AuthContext.jsx'
import { WorkspaceProvider } from './context/WorkspaceContext.jsx'
import AppLayout from './layouts/AppLayout.jsx'
import LoginPage from './pages/LoginPage.jsx'
import DashboardPage from './pages/DashboardPage.jsx'
import CandidatesPage from './pages/CandidatesPage.jsx'
import CandidateFormPage from './pages/CandidateFormPage.jsx'
import CandidateProfilePage from './pages/CandidateProfilePage.jsx'
import JobsPage from './pages/JobsPage.jsx'
import JobFormPage from './pages/JobFormPage.jsx'
import MatchingPage from './pages/MatchingPage.jsx'
import PipelinePage from './pages/PipelinePage.jsx'
import InterviewsPage from './pages/InterviewsPage.jsx'
import FollowUpsPage from './pages/FollowUpsPage.jsx'
import AnalyticsPage from './pages/AnalyticsPage.jsx'
import InsightsPage from './pages/InsightsPage.jsx'
import SettingsPage from './pages/SettingsPage.jsx'
import FeedbackPage from './pages/FeedbackPage.jsx'
import AssistantPage from './pages/AssistantPage.jsx'
import EmailAssistantPage from './pages/EmailAssistantPage.jsx'
import InitialScreenPage from './pages/InitialScreenPage.jsx'
import ArchitecturePage from './pages/ArchitecturePage.jsx'

function PrivateRoute({ children }) {
  const { user } = useAuth()
  return user ? children : <Navigate to="/login" replace />
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route
        path="/"
        element={(
          <PrivateRoute>
            <WorkspaceProvider>
              <AppLayout />
            </WorkspaceProvider>
          </PrivateRoute>
        )}
      >
        <Route index element={<DashboardPage />} />
        <Route path="candidates" element={<CandidatesPage />} />
        <Route path="candidates/new" element={<CandidateFormPage />} />
        <Route path="candidates/:id" element={<CandidateProfilePage />} />
        <Route path="jobs" element={<JobsPage />} />
        <Route path="jobs/new" element={<JobFormPage />} />
        <Route path="matching" element={<MatchingPage />} />
        <Route path="pipeline" element={<PipelinePage />} />
        <Route path="interviews" element={<InterviewsPage />} />
        <Route path="follow-ups" element={<FollowUpsPage />} />
        <Route path="analytics" element={<AnalyticsPage />} />
        <Route path="insights" element={<InsightsPage />} />
        <Route path="assistant" element={<AssistantPage />} />
        <Route path="email-assistant" element={<EmailAssistantPage />} />
        <Route path="initial-screen" element={<InitialScreenPage />} />
        <Route path="architecture" element={<ArchitecturePage />} />
        <Route path="settings" element={<SettingsPage />} />
        <Route path="feedback" element={<FeedbackPage />} />
      </Route>
    </Routes>
  )
}
