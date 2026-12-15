import { useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

export default function CandidateFormPage() {
  const { openCandidateModal } = useWorkspace()
  const navigate = useNavigate()

  useEffect(() => {
    openCandidateModal()
    navigate('/candidates', { replace: true })
  }, [])

  return null
}
