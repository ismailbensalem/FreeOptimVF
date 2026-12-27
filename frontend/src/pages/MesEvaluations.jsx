import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { Alerte, Chargement, dateHeure, Vide } from '../components/ui.jsx'

/** Chargeur : évaluations données ; transporteur : évaluations reçues. */
export default function MesEvaluations() {
  const { utilisateur } = useAuth()
  const [liste, setListe] = useState(null)
  const [erreur, setErreur] = useState(null)
  useEffect(() => {
    api('/reviews/mine').then(setListe).catch((e) => setErreur(e.message))
  }, [])
  const chargeur = utilisateur.role === 'CHARGEUR'
  const moyenne = liste?.length ? (liste.reduce((s, e) => s + e.note, 0) / liste.length).toFixed(1) : null
  return (
    <section>
      <div className="titre-page"><h1>{chargeur ? 'Mes évaluations' : 'Évaluations reçues'}</h1>{moyenne && <span className="badge badge-valide">Moyenne {moyenne}/5</span>}</div>
      {erreur && <Alerte>{erreur}</Alerte>}
      {!liste && !erreur && <Chargement />}
      {liste?.length === 0 && <Vide>{chargeur ? 'Vous pourrez évaluer le transporteur après chaque livraison.' : 'Aucune évaluation reçue pour le moment.'}</Vide>}
      {liste?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Mission</th><th>{chargeur ? 'Transporteur' : 'Chargeur'}</th><th>Note</th><th>Commentaire</th><th>Date</th></tr></thead>
            <tbody>
              {liste.map((e) => (
                <tr key={e.id}>
                  <td><Link to={`/missions/${e.missionId}`}>#{e.missionId}</Link></td>
                  <td>{chargeur ? e.transporteur : e.chargeur}</td>
                  <td className="nowrap"><span className="etoiles">{'★'.repeat(e.note)}{'☆'.repeat(5 - e.note)}</span></td>
                  <td>{e.commentaire || '—'}</td>
                  <td className="nowrap">{dateHeure(e.date)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
