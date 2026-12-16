import { useState } from 'react'
import EditStudentForm from './EditStudentForm'
import SyncPanel from './SyncPanel'
import './ProfileHeader.css'

const ACCOUNTS = [
  {
    label: 'Lichess',
    username: (s) => s.lichessUsername,
    url: (u) => `https://lichess.org/@/${encodeURIComponent(u)}`,
  },
  {
    label: 'Chess.com',
    username: (s) => s.chessComUsername,
    url: (u) => `https://www.chess.com/member/${encodeURIComponent(u)}`,
  },
]

export default function ProfileHeader({ student }) {
  const [isEditing, setIsEditing] = useState(false)

  const accounts = ACCOUNTS.filter((account) => account.username(student))

  return (
    <section className="card profile-header">
      {isEditing ? (
        <div className="profile-header__edit">
          <EditStudentForm student={student} onClose={() => setIsEditing(false)} />
        </div>
      ) : (
        <div className="profile-header__main">
          <div className="profile-header__info">
            <h1 className="profile-header__name">
              {student.firstName} {student.lastName}
            </h1>
            <p className="profile-header__email">{student.email}</p>

            {accounts.length > 0 && (
              <div className="profile-header__accounts">
                {accounts.map((account) => {
                  const username = account.username(student)
                  return (
                    <a
                      key={account.label}
                      href={account.url(username)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="profile-header__account"
                    >
                      {account.label} · {username}
                      <span aria-hidden="true"> ↗</span>
                    </a>
                  )
                })}
              </div>
            )}
          </div>

          <button
            type="button"
            className="button button--secondary"
            onClick={() => setIsEditing(true)}
          >
            Edit student
          </button>
        </div>
      )}

      <SyncPanel student={student} />
    </section>
  )
}