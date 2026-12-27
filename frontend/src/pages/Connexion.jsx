import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { espaceDuRole, useAuth } from '../auth/AuthContext.jsx'
import { Alerte, Champ } from '../components/ui.jsx'

export default function Connexion() {
  const { utilisateur, connecter, messageSession } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [motDePasse, setMotDePasse] = useState('')
  const [envoi, setEnvoi] = useState(false)
  const [erreur, setErreur] = useState(null)

  if (utilisateur) return <Navigate to={espaceDuRole(utilisateur.role)} replace />

  async function soumettre(e) {
    e.preventDefault()
    setErreur(null)
    setEnvoi(true)
    try {
      const u = await connecter(email, motDePasse)
      // Retour à la page demandée seulement si elle appartient à l'espace du rôle connecté
      // (évite d'envoyer un admin vers l'ancienne page d'un chargeur, par exemple).
      const depuis = location.state?.depuis
      const espace = espaceDuRole(u.role)
      navigate(depuis && depuis.startsWith(espace) ? depuis : espace, { replace: true })
    } catch (err) {
      setErreur(err.message)
    } finally {
      setEnvoi(false)
    }
  }

  const info = location.state?.message || messageSession

  return (
    <section className="formulaire-page">
      <h1>Connexion</h1>
      {info && <Alerte type="info">{info}</Alerte>}
      {erreur && <Alerte titre="Connexion impossible">{erreur}</Alerte>}
      <form onSubmit={soumettre} className="formulaire" noValidate>
        <Champ label="E-mail">
          <input type="email" autoComplete="username" required value={email}
                 onChange={(e) => setEmail(e.target.value)} autoFocus />
        </Champ>
        <Champ label="Mot de passe">
          <input type="password" autoComplete="current-password" required value={motDePasse}
                 onChange={(e) => setMotDePasse(e.target.value)} />
        </Champ>
        <button type="submit" className="bouton bouton-large" disabled={envoi || !email || !motDePasse}>
          {envoi ? 'Connexion…' : 'Se connecter'}
        </button>
      </form>
      <p className="lien-bas">
        Pas encore de compte ? <Link to="/inscription">Inscrire mon entreprise</Link>
      </p>
    </section>
  )
}
