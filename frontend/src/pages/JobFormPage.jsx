import { useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

export default function JobFormPage() {
  const { openJobModal } = useWorkspace()
  const navigate = useNavigate()

  useEffect(() => {
    openJobModal()
    navigate('/jobs', { replace: true })
  }, [])

  return null
}
