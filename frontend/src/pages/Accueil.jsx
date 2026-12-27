import { Link, Navigate } from 'react-router-dom'
import { espaceDuRole, useAuth } from '../auth/AuthContext.jsx'

export default function Accueil() {
  const { utilisateur } = useAuth()
  if (utilisateur) return <Navigate to={espaceDuRole(utilisateur.role)} replace />

  return (
    <section className="accueil" id="presentation">
      <h1>Le fret routier, sans trajets à vide.</h1>
      <p className="accroche">
        FretOptim met en relation les <strong>chargeurs</strong> qui ont des marchandises à transporter et les{' '}
        <strong>transporteurs</strong> qui disposent de camions.
      </p>
      <div className="actions">
        <Link to="/inscription" className="bouton">Inscrire mon entreprise</Link>
        <Link to="/connexion" className="bouton bouton-secondaire">Se connecter</Link>
      </div>
      <h2 id="fonctionnement" className="titre-section">Comment ça marche</h2>
      <div className="cartes-3">
        <article className="carte">
          <h2>1. Inscription</h2>
          <p>Chargeur ou transporteur, vous inscrivez votre entreprise. Un administrateur vérifie et valide le compte.</p>
        </article>
        <article className="carte">
          <h2>2. Mise en relation</h2>
          <p>Le chargeur publie sa demande ; les camions compatibles (type, capacité, ville, dates, disponibilité) sont trouvés par des règles claires et les transporteurs proposent un prix.</p>
        </article>
        <article className="carte">
          <h2>3. Suivi</h2>
          <p>Le chargeur compare les offres et en accepte une : elle devient une mission suivie statut par statut jusqu'à la livraison, puis évaluée.</p>
        </article>
      </div>
      <div className="cartes-3 espace-haut">
        <article className="carte"><h2>Pour les chargeurs</h2><p>Un seul espace pour publier, comparer les prix et suivre les expéditions.</p></article>
        <article className="carte"><h2>Pour les transporteurs</h2><p>Des demandes compatibles avec vos camions, moins de trajets à vide.</p></article>
        <article className="carte"><h2>Confiance</h2><p>Entreprises, chauffeurs et documents vérifiés par l'administrateur ; historique traçable.</p></article>
      </div>
    </section>
  )
}
