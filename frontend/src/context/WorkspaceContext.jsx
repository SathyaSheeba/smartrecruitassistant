import { createContext, useContext, useMemo, useState } from 'react'

const WorkspaceContext = createContext(null)

export function WorkspaceProvider({ children }) {
  const [jobModalOpen, setJobModalOpen] = useState(false)
  const [candidateModalOpen, setCandidateModalOpen] = useState(false)
  const [toast, setToast] = useState('')
  const [refreshKey, setRefreshKey] = useState(0)

  const value = useMemo(() => ({
    jobModalOpen,
    candidateModalOpen,
    toast,
    refreshKey,
    openJobModal: () => setJobModalOpen(true),
    closeJobModal: () => setJobModalOpen(false),
    openCandidateModal: () => setCandidateModalOpen(true),
    closeCandidateModal: () => setCandidateModalOpen(false),
    showToast: (message) => {
      setToast(message)
      window.setTimeout(() => setToast(''), 3200)
    },
    bumpRefresh: () => setRefreshKey((value) => value + 1)
  }), [jobModalOpen, candidateModalOpen, toast, refreshKey])

  return <WorkspaceContext.Provider value={value}>{children}</WorkspaceContext.Provider>
}

export function useWorkspace() {
  return useContext(WorkspaceContext)
}
