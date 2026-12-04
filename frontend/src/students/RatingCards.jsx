import { useQuery } from "@tanstack/react-query"
import { apiFetch } from "../api/client"
import RatingCard from "./RatingCard"
import './RatingCards.css'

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
    <section>
      <h2>Ratings</h2>
      <div className="rating-cards">
        {data.map((category) => (
          <RatingCard key={`${category.platform}-${category.timeClass}`} category={category} />
        ))}
      </div>
    </section>
  )
}