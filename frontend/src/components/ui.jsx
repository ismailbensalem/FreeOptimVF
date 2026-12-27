// Petits composants d'interface réutilisables : états de chargement, erreurs, badges de statut.

export function Chargement({ texte = 'Chargement…' }) {
  return (
    <div className="etat etat-chargement" role="status">
      <span className="spinner" aria-hidden="true" />
      {texte}
    </div>
  )
}

export function Alerte({ type = 'erreur', titre, children }) {
  return (
    <div className={`alerte alerte-${type}`} role={type === 'erreur' ? 'alert' : 'status'}>
      {titre && <strong>{titre}</strong>}
      {children && <div>{children}</div>}
    </div>
  )
}

export function Vide({ children }) {
  return <div className="etat etat-vide">{children}</div>
}

const LIBELLES_STATUT = {
  EN_ATTENTE: 'En attente',
  VALIDE: 'Validée',
  REFUSE: 'Refusée',
}

export function BadgeStatut({ statut }) {
  return <span className={`badge badge-${statut?.toLowerCase()}`}>{LIBELLES_STATUT[statut] ?? statut}</span>
}

export const LIBELLES_ROLE = {
  ADMIN: 'Administrateur',
  CHARGEUR: 'Chargeur',
  TRANSPORTEUR: 'Transporteur',
}

/** Date et heure au fuseau métier Africa/Casablanca (décision D6). */
export function dateHeure(iso) {
  if (!iso) return '—'
  return new Date(iso).toLocaleString('fr-FR', {
    timeZone: 'Africa/Casablanca',
    dateStyle: 'short',
    timeStyle: 'short',
  })
}

/** Champ de formulaire avec libellé et message d'erreur. */
export function Champ({ label, erreur, children, aide }) {
  return (
    <label className={`champ ${erreur ? 'champ-erreur' : ''}`}>
      <span className="champ-label">{label}</span>
      {children}
      {aide && !erreur && <span className="champ-aide">{aide}</span>}
      {erreur && <span className="champ-message">{erreur}</span>}
    </label>
  )
}
