// Affichage commun des offres.

export const LIBELLES_STATUT_OFFRE = { EN_ATTENTE: 'En attente', ACCEPTEE: 'Acceptée', NON_RETENUE: 'Non retenue' }
const CLASSES = { EN_ATTENTE: 'badge-en_attente', ACCEPTEE: 'badge-valide', NON_RETENUE: 'badge-inactif' }

export function BadgeOffre({ statut }) {
  return <span className={`badge ${CLASSES[statut] ?? ''}`}>{LIBELLES_STATUT_OFFRE[statut] ?? statut}</span>
}

export const mad = (v) => `${Number(v).toLocaleString('fr-FR', { minimumFractionDigits: 0, maximumFractionDigits: 2 })} MAD`

export function Note({ moyenne, nombre }) {
  if (!nombre) return <span className="note">Pas encore évalué</span>
  return <span title={`${nombre} évaluation(s)`}>{'★'.repeat(Math.round(moyenne))}{'☆'.repeat(5 - Math.round(moyenne))} <span className="note">{moyenne}/5 ({nombre})</span></span>
}
