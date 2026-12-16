import './ResultChip.css'

const RESULTS = {
  WIN: { label: 'Win', modifier: 'win' },
  LOSS: { label: 'Loss', modifier: 'loss' },
  DRAW: { label: 'Draw', modifier: 'draw' },
}

export default function ResultChip({ result }) {
  const { label, modifier } = RESULTS[result] ?? { label: 'Unknown', modifier: 'draw' }

  return <span className={`result-chip result-chip--${modifier}`}>{label}</span>
}