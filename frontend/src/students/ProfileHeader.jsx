import { useState } from "react" 
import EditStudentForm from "./EditStudentForm"

export default function ProfileHeader({ student }) {

  const [isEditing, setIsEditing] = useState(false)

  return (
    <div>
      <h1>{student.firstName} {student.lastName}</h1>
      <p>Email: {student.email}</p>

      {student.lichessUsername && (
        <p>
          <a
            href={`https://lichess.org/@/${student.lichessUsername}`}
            target="_blank"
            rel="noopener noreferrer"
          >
            Lichess: {student.lichessUsername}
          </a>
        </p>
      )}

      {student.chessComUsername && (
        <p>
          <a
            href={`https://www.chess.com/member/${student.chessComUsername}`}
            target="_blank"
            rel="noopener noreferrer"
          >
            Chess.com: {student.chessComUsername}
          </a>
        </p>
      )}

      {isEditing ? (
        <EditStudentForm student={student} onClose={() => setIsEditing(false)} />
      ) : (
        <button
          type="button"
          className="button button--secondary"
          onClick={() => setIsEditing(true)}
        >
          Edit student
        </button>
      )}
    </div>
  )
}