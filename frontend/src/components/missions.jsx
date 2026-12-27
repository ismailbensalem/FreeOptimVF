export const LIBELLES_STATUT_MISSION = {
  ATTRIBUEE: 'Attribuée', CHARGEE: 'Chargée', EN_TRANSIT: 'En transit', LIVREE: 'Livrée', CLOTUREE: 'Clôturée', ANNULEE: 'Annulée',
}
const CLASSES = {
  ATTRIBUEE: 'badge-en_attente', CHARGEE: 'badge-info', EN_TRANSIT: 'badge-info', LIVREE: 'badge-valide', CLOTUREE: 'badge-inactif', ANNULEE: 'badge-refuse',
}
export const ETAPES_MISSION = ['ATTRIBUEE', 'CHARGEE', 'EN_TRANSIT', 'LIVREE', 'CLOTUREE']

export function BadgeMission({ statut }) {
  return <span className={`badge ${CLASSES[statut] ?? ''}`}>{LIBELLES_STATUT_MISSION[statut] ?? statut}</span>
}

/** Frise des étapes de la mission. */
export function Frise({ statut }) {
  if (statut === 'ANNULEE') return <p className="alerte alerte-erreur">Mission annulée.</p>
  const courant = ETAPES_MISSION.indexOf(statut)
  return (
    <ol className="etapes frise">
      {ETAPES_MISSION.map((s, i) => (
        <li key={s} className={i === courant ? 'etape-active' : i < courant ? 'etape-faite' : ''}>{LIBELLES_STATUT_MISSION[s]}</li>
      ))}
    </ol>
  )
}
