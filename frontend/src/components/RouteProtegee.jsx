import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import { Chargement } from './ui.jsx'

/**
 * Protège une page côté interface (confort d'utilisation uniquement :
 * la vraie barrière de sécurité est le contrôle des rôles côté serveur).
 */
export default function RouteProtegee({ roles, children }) {
  const { utilisateur, verification } = useAuth()
  const location = useLocation()

  if (verification) return <Chargement texte="Vérification de la session…" />
  if (!utilisateur) return <Navigate to="/connexion" replace state={{ depuis: location.pathname }} />
  if (roles && !roles.includes(utilisateur.role)) return <Navigate to="/acces-interdit" replace />
  return children
}
