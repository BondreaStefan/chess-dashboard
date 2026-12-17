import './RatingCard.css'

import RatingChart from '../components/RatingChart'
import { PLATFORM_LABELS, TIME_CLASS_LABELS } from '../labels'

const STALE_AFTER_MS = 183 * 24 * 60 * 60 * 1000

export default function RatingCard({ category }) {
  const { platform, timeClass, current, games, lastPlayedAt, history } = category

  // eslint-disable-next-line react-hooks/purity -- staleness only needs day-level accuracy
  const isStale = Date.now() - new Date(lastPlayedAt).getTime() > STALE_AFTER_MS

  // change over the 6-month window: current rating minus the first one in it
  const change = history.length >= 2 ? current - history[0].rating : null

  return (
    <div className={`rating-card${isStale ? ' rating-card--stale' : ''}`}>
      <div className="rating-card__info">
        <span className="rating-card__label">
          {PLATFORM_LABELS[platform]} · {TIME_CLASS_LABELS[timeClass]}
        </span>

        <span className="rating-card__rating">
          {current}
          {!isStale && change !== null && <RatingChange change={change} />}
        </span>

        <span className="rating-card__meta">
          {isStale
            ? `Last played ${formatMonthYear(lastPlayedAt)}`
            : `${games} ${games === 1 ? 'game' : 'games'} in 6 months`}
        </span>
      </div>

      <RatingChart history={history} trend="STABLE" width={80} height={36} />
    </div>
  )
}

function RatingChange({ change }) {
  if (change === 0) {
    return <span className="rating-card__change">±0</span>
  }

  const direction = change > 0 ? 'up' : 'down'
  const arrow = change > 0 ? '▲' : '▼'

  return (
    <span className={`rating-card__change rating-card__change--${direction}`}>
      {arrow} {Math.abs(change)}
    </span>
  )
}

function formatMonthYear(isoDate) {
  return new Date(isoDate).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' })
}