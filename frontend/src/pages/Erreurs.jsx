import { Link } from 'react-router-dom'
import { espaceDuRole, useAuth } from '../auth/AuthContext.jsx'

export function AccesInterdit() {
  const { utilisateur } = useAuth()
  return (
    <section className="page-erreur">
      <h1>Accès interdit</h1>
      <p>Votre compte n'a pas les droits nécessaires pour afficher cette page.</p>
      <Link className="bouton" to={utilisateur ? espaceDuRole(utilisateur.role) : '/connexion'}>
        {utilisateur ? 'Retour à mon espace' : 'Se connecter'}
      </Link>
    </section>
  )
}

export function PageIntrouvable() {
  return (
    <section className="page-erreur">
      <h1>Page introuvable</h1>
      <p>Cette adresse ne correspond à aucune page de FretOptim.</p>
      <Link className="bouton" to="/">Retour à l'accueil</Link>
    </section>
  )
}
