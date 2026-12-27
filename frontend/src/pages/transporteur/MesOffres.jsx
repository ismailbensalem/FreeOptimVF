import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api/client.js'
import { BadgeOffre, mad } from '../../components/offres.jsx'
import { Alerte, Chargement, dateHeure, Vide } from '../../components/ui.jsx'

/** Offres envoyées par le transporteur et leur issue. */
export default function MesOffres() {
  const [offres, setOffres] = useState(null)
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    api('/offers/mine').then(setOffres).catch((e) => setErreur(e.message))
  }, [])

  return (
    <section>
      <div className="titre-page">
        <h1>Mes offres</h1>
        <Link className="bouton" to="/transporteur/demandes">Demandes compatibles</Link>
      </div>
      {erreur && <Alerte titre="Chargement impossible">{erreur}</Alerte>}
      {!offres && !erreur && <Chargement />}
      {offres?.length === 0 && <Vide>Aucune offre envoyée. Consultez les demandes compatibles avec vos camions.</Vide>}
      {offres?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Demande</th><th>Camion</th><th>Prix</th><th>Envoyée le</th><th>Statut</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {offres.map((o) => (
                <tr key={o.id}>
                  <td>{o.demandeResume}</td>
                  <td>{o.immatriculation}</td>
                  <td className="nowrap">{mad(o.prix)}</td>
                  <td className="nowrap">{dateHeure(o.dateProposition)}</td>
                  <td><BadgeOffre statut={o.statut} /></td>
                  <td>{o.missionId && <Link className="bouton bouton-secondaire bouton-petit" to={`/missions/${o.missionId}`}>Voir la mission</Link>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
