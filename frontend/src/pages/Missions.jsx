import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { dateFr, kg } from '../components/demandes.jsx'
import { BadgeMission, LIBELLES_STATUT_MISSION } from '../components/missions.jsx'
import { mad } from '../components/offres.jsx'
import { Alerte, Chargement, Vide } from '../components/ui.jsx'

/** Missions du chargeur ou du transporteur connecté. */
export default function Missions() {
  const { utilisateur } = useAuth()
  const [statut, setStatut] = useState('')
  const [missions, setMissions] = useState(null)
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    setMissions(null)
    api(`/missions${statut ? `?statut=${statut}` : ''}`).then(setMissions).catch((e) => setErreur(e.message))
  }, [statut])

  const transporteur = utilisateur.role === 'TRANSPORTEUR'
  return (
    <section>
      <div className="titre-page"><h1>{transporteur ? 'Mes missions' : 'Suivi de mes expéditions'}</h1></div>
      <div className="onglets" role="tablist">
        {[['', 'Toutes'], ...Object.entries(LIBELLES_STATUT_MISSION)].map(([v, l]) => (
          <button key={v} type="button" role="tab" aria-selected={statut === v} className={statut === v ? 'onglet onglet-actif' : 'onglet'}
                  onClick={() => setStatut(v)}>{l}</button>
        ))}
      </div>
      {erreur && <Alerte titre="Chargement impossible">{erreur}</Alerte>}
      {!missions && !erreur && <Chargement />}
      {missions?.length === 0 && <Vide>Aucune mission{statut ? ' dans cette catégorie' : ''}. Une mission est créée quand le chargeur accepte une offre.</Vide>}
      {missions?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>N°</th><th>Marchandise</th><th>Trajet</th><th>Dates</th><th>{transporteur ? 'Chargeur' : 'Transporteur'}</th><th>Prix</th><th>Statut</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {missions.map((m) => (
                <tr key={m.id}>
                  <td>#{m.id}</td>
                  <td>{m.marchandise}<div className="note">{kg(m.poidsKg)}</div></td>
                  <td>{m.villeDepart.nom} → {m.villeArrivee.nom}</td>
                  <td className="nowrap">{dateFr(m.dateDebut)} – {dateFr(m.dateFin)}</td>
                  <td>{transporteur ? m.chargeur.libelle : m.transporteur.libelle}<div className="note">Camion {m.camion.libelle}</div></td>
                  <td className="nowrap">{mad(m.prix)}</td>
                  <td><BadgeMission statut={m.statut} />{m.actions.some((a) => a.startsWith('STATUT_') || a === 'EVALUER' || a === 'AFFECTER_CHAUFFEUR') && <div className="note">Action attendue</div>}</td>
                  <td><Link className="bouton bouton-petit" to={`/missions/${m.id}`}>Suivre</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
