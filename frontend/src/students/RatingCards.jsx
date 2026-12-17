import './RatingCards.css'

import { useQuery } from "@tanstack/react-query"
import { apiFetch } from "../api/client"
import RatingCard from "./RatingCard"

export default function RatingCards({ studentId }) {

  const { data, isPending, isError } = useQuery({
    queryKey: ['ratings', studentId],
    queryFn: () => apiFetch(`/stats/ratings?studentId=${studentId}`),
  })

  if (isPending) return <p>Loading ratings...</p>
  if (isError) return <p>Could not load ratings.</p>

  if (data.length === 0) {
    return <p>No ratings available.</p>
  }

  return (
      <div className="rating-cards">
        {data.map((category) => (
          <RatingCard key={`${category.platform}-${category.timeClass}`} category={category} />
        ))}
      </div>
  )
}