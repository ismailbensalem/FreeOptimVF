// Affichage commun des demandes de transport (chargeur et admin).

export const LIBELLES_STATUT_DEMANDE = {
  PUBLIEE: 'Publiée',
  ATTRIBUEE: 'Attribuée',
  EXPIREE: 'Expirée',
  ANNULEE: 'Annulée',
  CLOTUREE: 'Clôturée',
}

const CLASSES = {
  PUBLIEE: 'badge-en_attente',
  ATTRIBUEE: 'badge-valide',
  EXPIREE: 'badge-inactif',
  ANNULEE: 'badge-refuse',
  CLOTUREE: 'badge-inactif',
}

export function BadgeDemande({ statut }) {
  return <span className={`badge ${CLASSES[statut] ?? ''}`}>{LIBELLES_STATUT_DEMANDE[statut] ?? statut}</span>
}

export const dateFr = (iso) => (iso ? new Date(`${iso}T00:00:00`).toLocaleDateString('fr-FR') : '—')
export const kg = (v) => `${Number(v).toLocaleString('fr-FR')} kg`
