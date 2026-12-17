import './StudentStats.css'

import { useQuery } from "@tanstack/react-query"
import { apiFetch } from "../api/client"

export default function StudentStats({ studentId }) {

  const { data, isPending, isError } = useQuery({
    queryKey: ['stats', studentId],
    queryFn: () => apiFetch(`/stats?studentId=${studentId}`),
  })

  if (isPending) return <p>Loading statistics...</p>
  if (isError) return <p>Could not load statistics.</p>

  const {
    total, wins, losses, draws,
    gamesAsWhite, winRateAsWhite,
    gamesAsBlack, winRateAsBlack,
  } = data

  if (total === 0) {
    return <p>No games imported yet.</p>
  }

  const share = (count) => (count / total) * 100

  return (
    <section className="card stats">
      <div className="stats__summary">
        <Stat label="Games" value={total} />
        <Stat label="Wins" value={wins} share={share(wins)} />
        <Stat label="Draws" value={draws} share={share(draws)} />
        <Stat label="Losses" value={losses} share={share(losses)} />
      </div>

      <div className="stats__bar" role="img" aria-label={`${wins} wins, ${draws} draws, ${losses} losses`}>
        <span className="stats__segment stats__segment--win" style={{ width: `${share(wins)}%` }} />
        <span className="stats__segment stats__segment--draw" style={{ width: `${share(draws)}%` }} />
        <span className="stats__segment stats__segment--loss" style={{ width: `${share(losses)}%` }} />
      </div>

      <div className="stats__colors">
        <ColorRow label="As white" games={gamesAsWhite} winRate={winRateAsWhite} />
        <ColorRow label="As black" games={gamesAsBlack} winRate={winRateAsBlack} />
      </div>
    </section>
  )
}

function Stat({ label, value, share }) {
  return (
    <div className="stat">
      <span className="stat__label">{label}</span>
      <span className="stat__value">
        {value}
        {share !== undefined && <span className="stat__share">{Math.round(share)}%</span>}
      </span>
    </div>
  )
}

function ColorRow({ label, games, winRate }) {
  return (
    <div className="stats__color-row">
      <span className="stats__color-label">{label}</span>
      <div className="stats__bar">
        <span className="stats__segment stats__segment--win" style={{ width: `${winRate}%` }} />
      </div>
      <span className="stats__color-value">
        {Math.round(winRate)}% wins · {games} {games === 1 ? 'game' : 'games'}
      </span>
    </div>
  )
}