import { useCallback, useEffect, useState } from 'react'

// Page technique du lot 0 : affiche le résultat réel de GET /api/health.
export default function HealthPage() {
  const [state, setState] = useState({ loading: true, httpStatus: null, data: null, error: null })

  const check = useCallback(async () => {
    setState((s) => ({ ...s, loading: true, error: null }))
    try {
      const response = await fetch('/api/health', { headers: { Accept: 'application/json' } })
      const isJson = (response.headers.get('content-type') || '').includes('application/json')
      const data = isJson ? await response.json() : null
      // 502/504 sans JSON : le proxy Vite n'arrive pas à joindre WildFly.
      const unreachable = !data && (response.status === 502 || response.status === 504)
      setState({
        loading: false,
        httpStatus: response.status,
        data,
        error: data
          ? null
          : unreachable
            ? 'Backend injoignable : WildFly est-il démarré (scripts\\start-wildfly.ps1) ?'
            : `Réponse inattendue du serveur (HTTP ${response.status})`,
      })
    } catch {
      setState({ loading: false, httpStatus: null, data: null, error: 'Backend injoignable : WildFly est-il démarré ?' })
    }
  }, [])

  useEffect(() => {
    check()
  }, [check])

  const { loading, httpStatus, data, error } = state
  const db = data?.database

  return (
    <main className="page">
      <header className="header">
        <h1>FretOptim</h1>
        <p className="subtitle">État technique de la plateforme</p>
      </header>

      <section className="card" aria-live="polite">
        <div className="card-head">
          <h2>Santé du système</h2>
          <button type="button" onClick={check} disabled={loading}>
            {loading ? 'Vérification…' : 'Revérifier'}
          </button>
        </div>

        {error && <p className="alert">{error}</p>}

        {data && (
          <dl className="grid">
            <Item label="Backend (WildFly)" value="Répond" ok />
            <Item label="Statut global" value={data.status} ok={data.status === 'UP'} />
            <Item label="Code HTTP" value={httpStatus} ok={httpStatus === 200} />
            <Item label="PostgreSQL" value={db?.status} ok={db?.status === 'UP'} />
            {db?.status === 'UP' && (
              <>
                <Item label="Base" value={db.name} />
                <Item label="Version PostgreSQL" value={db.version} />
                <Item label="Version du schéma" value={db.schemaVersion ?? 'non migré'} />
              </>
            )}
            {db?.message && <Item label="Message" value={db.message} ok={false} />}
            <Item label="Temps de réponse base" value={`${db?.responseTimeMs ?? '?'} ms`} />
            <Item label="Horodatage serveur" value={new Date(data.timestamp).toLocaleString('fr-FR', { timeZone: 'Africa/Casablanca' })} />
          </dl>
        )}
      </section>
    </main>
  )
}

function Item({ label, value, ok }) {
  const badge = ok === undefined ? '' : ok ? 'badge ok' : 'badge ko'
  return (
    <div className="item">
      <dt>{label}</dt>
      <dd>{badge ? <span className={badge}>{String(value)}</span> : String(value)}</dd>
    </div>
  )
}
