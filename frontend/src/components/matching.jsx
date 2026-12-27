// Affichage d'un résultat de matching : critères C1…C6, OK ou non, avec l'explication.

export function Criteres({ criteres }) {
  return (
    <ul className="criteres">
      {criteres.map((c) => (
        <li key={c.code} className={c.ok ? 'critere-ok' : 'critere-ko'}>
          <span className="critere-icone" aria-hidden="true">{c.ok ? '✓' : '✗'}</span>
          <strong>{c.libelle}</strong> — {c.detail}
          <span className="sr-only">{c.ok ? ' (satisfait)' : ' (non satisfait)'}</span>
        </li>
      ))}
    </ul>
  )
}

export function EvaluationCamion({ evaluation: e, children }) {
  return (
    <div className={`evaluation ${e.compatible ? 'evaluation-ok' : 'evaluation-ko'}`}>
      <div className="evaluation-entete">
        <strong>{e.immatriculation}</strong>
        <span className="note"> · {e.typeCamion} · {Number(e.capaciteKg).toLocaleString('fr-FR')} kg</span>
        <span className={`badge ${e.compatible ? 'badge-valide' : 'badge-refuse'}`}>{e.compatible ? 'Compatible' : 'Exclu'}</span>
      </div>
      <Criteres criteres={e.criteres} />
      {children}
    </div>
  )
}
