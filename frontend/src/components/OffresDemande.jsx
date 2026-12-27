import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client.js'
import { BadgeOffre, mad, Note } from './offres.jsx'
import { Alerte, Chargement, dateHeure } from './ui.jsx'

/** Comparaison des offres reçues pour une demande et acceptation d'une seule offre (RM4). */
export default function OffresDemande({ demande, onAcceptee }) {
  const [offres, setOffres] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [envoi, setEnvoi] = useState(false)

  const charger = useCallback(() => {
    api(`/transport-requests/${demande.id}/offers`).then(setOffres).catch((e) => setErreur(e.message))
  }, [demande.id])

  useEffect(() => {
    charger()
  }, [charger])

  async function accepter(o) {
    if (!window.confirm(`Accepter l'offre de ${o.transporteur.libelle} à ${mad(o.prix)} ? Les autres offres seront automatiquement non retenues.`)) return
    setErreur(null)
    setEnvoi(true)
    try {
      const m = await api(`/offers/${o.id}/accept`, { method: 'POST' })
      onAcceptee?.(`Offre de ${o.transporteur.libelle} acceptée : mission #${m.missionId} créée.`)
    } catch (e) {
      setErreur(e.message)
      charger()
    } finally {
      setEnvoi(false)
    }
  }

  if (!offres && !erreur) return <Chargement texte="Chargement des offres…" />
  return (
    <div className="espace-haut">
      <h3>Offres reçues ({offres?.length ?? 0})</h3>
      {erreur && <Alerte>{erreur}</Alerte>}
      {offres?.length === 0 && <p className="note">Aucune offre pour le moment. Les transporteurs disposant d'un camion compatible ont été prévenus.</p>}
      {offres?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Transporteur</th><th>Camion proposé</th><th>Prix</th><th>Proposée le</th><th>Commentaire</th><th>Statut</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {offres.map((o) => (
                <tr key={o.id}>
                  <td><strong>{o.transporteur.libelle}</strong><div><Note moyenne={o.noteMoyenneTransporteur} nombre={o.nombreEvaluations} /></div></td>
                  <td>{o.immatriculation}<div className="note">{o.typeCamion} · {Number(o.capaciteKg).toLocaleString('fr-FR')} kg</div></td>
                  <td className="nowrap"><strong>{mad(o.prix)}</strong></td>
                  <td className="nowrap">{dateHeure(o.dateProposition)}</td>
                  <td>{o.commentaire || '—'}</td>
                  <td><BadgeOffre statut={o.statut} /></td>
                  <td>
                    {o.statut === 'EN_ATTENTE' && demande.statut === 'PUBLIEE' && (
                      <button type="button" className="bouton bouton-petit" disabled={envoi} onClick={() => accepter(o)}>Accepter</button>
                    )}
                    {o.missionId && <Link className="bouton bouton-secondaire bouton-petit" to={`/missions/${o.missionId}`}>Voir la mission</Link>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
