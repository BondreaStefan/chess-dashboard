import RatingChart from '../components/RatingChart'
import { PLATFORM_LABELS, TIME_CLASS_LABELS } from '../labels'
import './RatingCard.css'

const STALE_AFTER_MS = 183 * 24 * 60 * 60 * 1000

export default function RatingCard({ category }) {
  const { platform, timeClass, current, games, lastPlayedAt, history } = category

  // eslint-disable-next-line react-hooks/purity -- staleness only needs day-level accuracy
  const isStale = Date.now() - new Date(lastPlayedAt).getTime() > STALE_AFTER_MS

  return (
    <div className={`rating-card${isStale ? ' rating-card--stale' : ''}`}>
      <div className="rating-card__header">
        <span className="rating-card__label">
          {PLATFORM_LABELS[platform]} · {TIME_CLASS_LABELS[timeClass]}
        </span>
        <span className="rating-card__games">
          {games} {games === 1 ? 'game' : 'games'}
        </span>
      </div>

      <span className="rating-card__rating">{current}</span>

      <RatingChart history={history} trend="STABLE" width={260} height={80} />

      {isStale && (
        <span className="rating-card__last-played">
          Last played {formatMonthYear(lastPlayedAt)}
        </span>
      )}
    </div>
  )
}

function formatMonthYear(isoDate) {
  return new Date(isoDate).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' })
}