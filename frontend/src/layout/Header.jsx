import { useAuth } from '../auth/AuthContext'
import { Link, NavLink } from 'react-router'
import './Header.css'

export function Header() {
  const { user, logout } = useAuth()

  return (
    <header className="app-header">
      <div className="app-header__inner">
        <Link to="/dashboard" className="app-header__logo">Chess Dashboard</Link>

        <nav className="app-header__nav">
          <NavLink to="/dashboard">Dashboard</NavLink>
          <NavLink to="/students">Students</NavLink>
        </nav>

        <div className="app-header__user">
          <span>{user.email}</span>
          <button type="button" className="button button--ghost button--small" onClick={logout}>
            Logout
          </button>
        </div>
      </div>
    </header>
  )
}