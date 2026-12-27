import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client.js'

const ENCOURS = ['ATTRIBUEE', 'CHARGEE', 'EN_TRANSIT']

function Tuile({ libelle, valeur, detail, lien }) {
  return (
    <Link to={lien} className="tuile tuile-lien">
      <span className="tuile-libelle">{libelle}</span>
      <span className="tuile-valeur">{valeur ?? '…'}</span>
      {detail && <span className="tuile-detail">{detail}</span>}
    </Link>
  )
}

/** Indicateurs du tableau de bord, calculés à partir des API réelles (aucune donnée fictive). */
export default function Indicateurs({ role }) {
  const [v, setV] = useState({})

  useEffect(() => {
    let actif = true
    const charger = async () => {
      try {
        if (role === 'CHARGEUR') {
          const [demandes, missions] = await Promise.all([api('/transport-requests?size=100'), api('/missions')])
          const publiees = demandes.items.filter((d) => d.statut === 'PUBLIEE')
          if (actif) setV({
            publiees: publiees.length,
            offres: publiees.reduce((s, d) => s + d.nombreOffres, 0),
            encours: missions.filter((m) => ENCOURS.includes(m.statut)).length,
            aEvaluer: missions.filter((m) => m.actions.includes('EVALUER')).length,
            aCloturer: missions.filter((m) => m.actions.includes('STATUT_CLOTUREE')).length,
          })
        } else {
          const [compatibles, offres, missions, camions] = await Promise.all([
            api('/transport-requests/compatible'), api('/offers/mine'), api('/missions'), api('/trucks')])
          if (actif) setV({
            compatibles: compatibles.length,
            offres: offres.filter((o) => o.statut === 'EN_ATTENTE').length,
            encours: missions.filter((m) => ENCOURS.includes(m.statut)).length,
            actions: missions.filter((m) => m.actions.some((a) => a.startsWith('STATUT_') || a === 'AFFECTER_CHAUFFEUR')).length,
            camions: camions.filter((c) => c.etat === 'ACTIF').length,
          })
        }
      } catch {
        if (actif) setV({ erreur: true })
      }
    }
    charger()
    return () => { actif = false }
  }, [role])

  if (v.erreur) return <p className="note">Indicateurs indisponibles pour le moment.</p>
  return role === 'CHARGEUR' ? (
    <div className="tuiles">
      <Tuile libelle="Demandes ouvertes aux offres" valeur={v.publiees} lien="/chargeur/demandes" />
      <Tuile libelle="Offres reçues à comparer" valeur={v.offres} lien="/chargeur/demandes" />
      <Tuile libelle="Expéditions en cours" valeur={v.encours} lien="/chargeur/missions" />
      <Tuile libelle="Livraisons à confirmer / évaluer" valeur={v.aCloturer === undefined ? undefined : v.aCloturer + v.aEvaluer}
             detail={v.aEvaluer ? `${v.aEvaluer} évaluation(s) en attente` : undefined} lien="/chargeur/missions" />
    </div>
  ) : (
    <div className="tuiles">
      <Tuile libelle="Demandes compatibles" valeur={v.compatibles} lien="/transporteur/demandes" />
      <Tuile libelle="Offres en attente de réponse" valeur={v.offres} lien="/transporteur/offres" />
      <Tuile libelle="Missions en cours" valeur={v.encours} detail={v.actions ? `${v.actions} action(s) à faire` : undefined} lien="/transporteur/missions" />
      <Tuile libelle="Camions actifs" valeur={v.camions} lien="/transporteur/camions" />
    </div>
  )
}
