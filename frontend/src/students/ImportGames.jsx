import './ImportGames.css'

import { useState } from "react"
import { useQueryClient, useMutation } from "@tanstack/react-query"
import { apiFetch } from "../api/client"

export default function ImportGames({ studentId }) {

  const [file, setFile] = useState(null)
  const queryClient = useQueryClient()

  const mutation = useMutation({
    mutationFn: (file) => {
      const formData = new FormData()
      formData.append('studentId', studentId)
      formData.append('file', file)
      return apiFetch('/games/import/file', { method: 'POST', body: formData })
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['games', studentId] })
      queryClient.invalidateQueries({ queryKey: ['stats', studentId] })
      queryClient.invalidateQueries({ queryKey: ['ratings', studentId] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
    },
  })

  function handleSubmit(e) {
    e.preventDefault()
    mutation.mutate(file)
  }

  return (
    <form className="card import-games" onSubmit={handleSubmit}>
      <p className="import-games__hint">
        Upload a PGN file exported from Lichess or Chess.com. Games in which this student didn't play are skipped.
      </p>

      <label className="import-games__field">
        PGN file
        <input type="file" accept=".pgn" onChange={(e) => setFile(e.target.files[0] ?? null)} />
      </label>

      <div>
        <button type="submit" className="button button--primary" disabled={!file || mutation.isPending}>
          {mutation.isPending ? 'Importing...' : 'Import games'}
        </button>
      </div>

      {mutation.isSuccess && (
        <p className="import-games__message">
          Imported {mutation.data.imported} {mutation.data.imported === 1 ? 'game' : 'games'}
          {mutation.data.duplicates > 0 && `, ${mutation.data.duplicates} already imported`}
          {mutation.data.skipped > 0 && `, skipped ${mutation.data.skipped} not played by this student`}.
        </p>
      )}

      {mutation.isError && (
        <p className="import-games__message import-games__message--error">{mutation.error.message}</p>
      )}
    </form>
  )
}