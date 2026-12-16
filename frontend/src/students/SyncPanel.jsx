import './SyncPanel.css'

import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import { apiFetch } from "../api/client"
import { useEffect, useRef } from 'react'
import { PLATFORM_LABELS } from '../labels'

const PLATFORMS = [
  { key: 'LICHESS', username: (s) => s.lichessUsername },
  { key: 'CHESS_COM', username: (s) => s.chessComUsername },
]

export default function SyncPanel({ student }) {

  const studentId = student.id
  const queryClient = useQueryClient()

  const { data: statuses = [] } = useQuery({
    queryKey: ['sync', studentId],
    queryFn: () => apiFetch(`/students/${studentId}/sync`),
    refetchInterval: (query) =>
      query.state.data?.some((s) => s.status === 'RUNNING') ? 2000 : false,
  })

  const sync = useMutation({
    mutationFn: () => apiFetch(`/students/${studentId}/sync`, { method: 'POST' }),
    onSuccess: (data) => queryClient.setQueryData(['sync', studentId], data),
  })

  const isRunning = statuses.some((s) => s.status === 'RUNNING')
  const wasRunning = useRef(false)

  useEffect(() => {
    if (wasRunning.current && !isRunning) {
      queryClient.invalidateQueries({ queryKey: ['games', studentId] })
      queryClient.invalidateQueries({ queryKey: ['stats', studentId] })
      queryClient.invalidateQueries({ queryKey: ['ratings', studentId] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
    }
    wasRunning.current = isRunning
  }, [isRunning, studentId, queryClient])

  const configured = PLATFORMS.filter((p) => p.username(student))
  if (configured.length === 0) {
    return null
  }

  return (
    <div className="sync-panel">
      {configured.map((platform) => {
        const status = statuses.find((s) => s.platform === platform.key)
        return (
          <span key={platform.key} className="sync-panel__status">
            <span className={`sync-panel__dot sync-panel__dot--${statusTone(status)}`} aria-hidden="true" />
            {PLATFORM_LABELS[platform.key]} · {describeStatus(status)}
          </span>
        )
      })}

      <button
        type="button"
        className="button button--secondary button--small sync-panel__button"
        onClick={() => sync.mutate()}
        disabled={isRunning || sync.isPending}
      >
        {isRunning ? 'Syncing...' : 'Sync now'}
      </button>

      {sync.isError && <p className="sync-panel__error">{sync.error.message}</p>}
    </div>
  )
}

function describeStatus(status) {
  if (!status) return 'Not synced yet'
  if (status.status === 'RUNNING') return 'Syncing...'
  if (status.status === 'FAILED') return `Failed: ${status.lastError}`
  return status.lastSyncedAt ? `Last synced ${timeAgo(status.lastSyncedAt)}` : 'Not synced yet'
}

const relative = new Intl.RelativeTimeFormat('en', { numeric: 'auto' })

function timeAgo(isoDate) {
  const minutes = Math.round((new Date(isoDate) - Date.now()) / 60000)

  if (Math.abs(minutes) < 60)
    return relative.format(minutes, 'minute')

  const hours = Math.round(minutes / 60)

  if (Math.abs(hours) < 24)
    return relative.format(hours, 'hour')

  return relative.format(Math.round(hours / 24), 'day')
}

function statusTone(status) {
  if (!status) return 'idle'
  if (status.status === 'RUNNING') return 'running'
  if (status.status === 'FAILED') return 'failed'
  return 'ok'
}