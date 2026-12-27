import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client.js'
import { TableauDocuments } from '../components/documents.jsx'
import { Alerte, BadgeStatut, Chargement, dateHeure, LIBELLES_ROLE, Vide } from '../components/ui.jsx'

const ONGLETS = [
  ['EN_ATTENTE', 'En attente'],
  ['VALIDE', 'Validées'],
  ['REFUSE', 'Refusées'],
  ['', 'Toutes'],
]
const TAILLE = 20

export default function AdminEntreprises() {
  const [statut, setStatut] = useState('EN_ATTENTE')
  const [saisie, setSaisie] = useState('')
  const [recherche, setRecherche] = useState('')
  const [page, setPage] = useState(0)
  const [donnees, setDonnees] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [selection, setSelection] = useState(null) // détail d'une entreprise
  const [message, setMessage] = useState(null)

  const charger = useCallback(async () => {
    setErreur(null)
    setDonnees(null)
    try {
      const filtre = (statut ? `statut=${statut}&` : '') + (recherche ? `q=${encodeURIComponent(recherche)}&` : '')
      setDonnees(await api(`/admin/companies?${filtre}page=${page}&size=${TAILLE}`))
    } catch (e) {
      setErreur(e)
    }
  }, [statut, page, recherche])

  useEffect(() => {
    charger()
  }, [charger])

  async function ouvrir(id) {
    setMessage(null)
    try {
      setSelection(await api(`/admin/companies/${id}`))
    } catch (e) {
      setMessage({ type: 'erreur', texte: e.message })
    }
  }

  function apresDecision(entreprise, texte) {
    setSelection(null)
    setMessage({ type: 'succes', texte: `${entreprise.raisonSociale} : ${texte}` })
    charger()
  }

  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / TAILLE)) : 1

  return (
    <section>
      <div className="titre-page">
        <h1>Validation des entreprises</h1>
      </div>

      <div className="onglets" role="tablist">
        {ONGLETS.map(([valeur, libelle]) => (
          <button key={libelle} type="button" role="tab" aria-selected={statut === valeur}
                  className={statut === valeur ? 'onglet onglet-actif' : 'onglet'}
                  onClick={() => { setStatut(valeur); setPage(0); setMessage(null) }}>
            {libelle}
          </button>
        ))}
      </div>

      <form className="recherche" role="search" onSubmit={(e) => { e.preventDefault(); setPage(0); setRecherche(saisie.trim()) }}>
        <label className="sr-only" htmlFor="recherche-entreprise">Rechercher une entreprise</label>
        <input id="recherche-entreprise" type="search" placeholder="Raison sociale ou n° RC" value={saisie} onChange={(e) => setSaisie(e.target.value)} />
        <button type="submit" className="bouton bouton-secondaire">Rechercher</button>
        {recherche && <button type="button" className="bouton bouton-secondaire" onClick={() => { setSaisie(''); setRecherche('') }}>Effacer</button>}
      </form>

      {message && <Alerte type={message.type}>{message.texte}</Alerte>}
      {erreur && (
        <Alerte titre={erreur.status === 403 ? 'Accès interdit' : 'Chargement impossible'}>{erreur.message}</Alerte>
      )}
      {!donnees && !erreur && <Chargement />}
      {donnees && donnees.items.length === 0 && <Vide>Aucune entreprise dans cette catégorie.</Vide>}

      {donnees && donnees.items.length > 0 && (
        <>
          <div className="tableau-conteneur">
            <table className="tableau">
              <thead>
                <tr>
                  <th>Entreprise</th>
                  <th>Type</th>
                  <th>Ville</th>
                  <th>N° RC</th>
                  <th>Inscrite le</th>
                  <th>Statut</th>
                  <th><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {donnees.items.map((e) => (
                  <tr key={e.id}>
                    <td>{e.raisonSociale}</td>
                    <td>{LIBELLES_ROLE[e.type]}</td>
                    <td>{e.ville}</td>
                    <td>{e.numeroRC}</td>
                    <td>{dateHeure(e.dateCreation)}</td>
                    <td><BadgeStatut statut={e.statut} /></td>
                    <td><button type="button" className="bouton bouton-petit" onClick={() => ouvrir(e.id)}>
                      {e.statut === 'EN_ATTENTE' ? 'Examiner' : 'Voir'}
                    </button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="pagination">
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page === 0}
                    onClick={() => setPage(page - 1)}>Précédent</button>
            <span>Page {page + 1} / {pages} — {donnees.total} entreprise(s)</span>
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page + 1 >= pages}
                    onClick={() => setPage(page + 1)}>Suivant</button>
          </div>
        </>
      )}

      {selection && (
        <DetailEntreprise entreprise={selection} onFermer={() => setSelection(null)} onDecision={apresDecision}
                          onRecharger={() => ouvrir(selection.id)} />
      )}
    </section>
  )
}

/** Pièces déposées par l'entreprise : téléchargement et décision (valider / refuser avec motif). */
function DocumentsAdmin({ entreprise: e, onMaj }) {
  const [refus, setRefus] = useState(null) // document en cours de refus
  const [motif, setMotif] = useState('')
  const [envoi, setEnvoi] = useState(false)
  const [message, setMessage] = useState(null)

  async function decider(d, action) {
    if (action === 'reject' && !motif.trim()) {
      setMessage({ type: 'erreur', texte: 'Le motif du refus est obligatoire.' })
      return
    }
    setEnvoi(true)
    setMessage(null)
    try {
      await api(`/admin/documents/${d.id}/${action}`, {
        method: 'POST',
        body: action === 'reject' ? { motif } : undefined,
      })
      setRefus(null)
      setMotif('')
      setMessage({ type: 'succes', texte: `${d.typeLibelle} : document ${action === 'reject' ? 'refusé' : 'validé'}.` })
      onMaj()
    } catch (err) {
      setMessage({ type: 'erreur', texte: err.message })
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <>
      <h3>Pièces justificatives</h3>
      {e.piecesObligatoiresManquantes.length > 0 && (
        <Alerte type="attention" titre="Pièces obligatoires sans document validé">
          {e.piecesObligatoiresManquantes.join(', ')}
        </Alerte>
      )}
      {message && <Alerte type={message.type}>{message.texte}</Alerte>}
      {e.documents.length === 0 ? (
        <p className="note">Aucune pièce déposée.</p>
      ) : (
        <TableauDocuments documents={e.documents}
                          onErreur={(texte) => setMessage({ type: 'erreur', texte })}
                          actions={(d) => d.statut === 'EN_ATTENTE' && (
                            <>
                              <button type="button" className="bouton bouton-petit" disabled={envoi}
                                      onClick={() => decider(d, 'validate')}>Valider</button>
                              <button type="button" className="bouton bouton-danger bouton-petit" disabled={envoi}
                                      onClick={() => { setRefus(d); setMotif(''); setMessage(null) }}>Refuser</button>
                            </>
                          )} />
      )}
      {refus && (
        <div className="encart">
          <label className="champ">
            <span className="champ-label">Motif du refus de « {refus.typeLibelle} » (obligatoire)</span>
            <textarea rows={2} maxLength={1000} value={motif} onChange={(ev) => setMotif(ev.target.value)} autoFocus />
          </label>
          <div className="actions actions-droite">
            <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => setRefus(null)}
                    disabled={envoi}>Annuler</button>
            <button type="button" className="bouton bouton-danger bouton-petit" onClick={() => decider(refus, 'reject')}
                    disabled={envoi}>Confirmer le refus du document</button>
          </div>
        </div>
      )}
    </>
  )
}

/** Camions et chauffeurs d'un transporteur ; vérification des chauffeurs (identité et permis). */
function FlotteAdmin({ entreprise: e, onMaj }) {
  const [refus, setRefus] = useState(null)
  const [motif, setMotif] = useState('')
  const [envoi, setEnvoi] = useState(false)
  const [message, setMessage] = useState(null)

  async function decider(c, action) {
    if (action === 'reject' && !motif.trim()) {
      setMessage({ type: 'erreur', texte: 'Le motif du refus est obligatoire.' })
      return
    }
    setEnvoi(true)
    setMessage(null)
    try {
      await api(`/admin/drivers/${c.id}/${action}`, { method: 'POST', body: action === 'reject' ? { motif } : undefined })
      setRefus(null)
      setMotif('')
      setMessage({ type: 'succes', texte: `${c.prenom} ${c.nom} : chauffeur ${action === 'reject' ? 'refusé' : 'validé'}.` })
      onMaj()
    } catch (err) {
      setMessage({ type: 'erreur', texte: err.message })
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <>
      <h3>Camions ({e.camions.length})</h3>
      {e.camions.length === 0 ? <p className="note">Aucun camion.</p> : (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Immatriculation</th><th>Type</th><th>Capacité</th><th>Ville</th><th>État</th><th>Pièces manquantes</th></tr></thead>
            <tbody>
              {e.camions.map((c) => (
                <tr key={c.id}>
                  <td>{c.immatriculation}</td><td>{c.typeCamion.libelle}</td>
                  <td className="nowrap">{Number(c.capaciteKg).toLocaleString('fr-FR')} kg</td>
                  <td>{c.villeActuelle.libelle}</td><td>{c.etat === 'ACTIF' ? 'Actif' : 'Indisponible'}</td>
                  <td>{c.piecesObligatoiresManquantes.join(', ') || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h3>Chauffeurs ({e.chauffeurs.length})</h3>
      {message && <Alerte type={message.type}>{message.texte}</Alerte>}
      {e.chauffeurs.length === 0 ? <p className="note">Aucun chauffeur.</p> : (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Chauffeur</th><th>Permis</th><th>Expiration</th><th>Vérification</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {e.chauffeurs.map((c) => (
                <tr key={c.id}>
                  <td>{c.prenom} {c.nom}<div className="note">CIN {c.numeroIdentite}</div></td>
                  <td>{c.numeroPermis}<div className="note">Catégorie {c.categoriePermis}</div></td>
                  <td className="nowrap">{new Date(`${c.expirationPermis}T00:00:00`).toLocaleDateString('fr-FR')}
                    {c.permisExpire && <div><span className="badge badge-refuse">Expiré</span></div>}</td>
                  <td><BadgeStatut statut={c.statut} />{c.motif && <div className="note">Motif : {c.motif}</div>}
                    {c.piecesObligatoiresManquantes.length > 0 && <div className="note">Pièces manquantes : {c.piecesObligatoiresManquantes.join(', ')}</div>}</td>
                  <td>
                    {c.statut === 'EN_ATTENTE' && (
                      <div className="actions-ligne">
                        <button type="button" className="bouton bouton-petit" disabled={envoi} onClick={() => decider(c, 'validate')}>Valider</button>
                        <button type="button" className="bouton bouton-danger bouton-petit" disabled={envoi}
                                onClick={() => { setRefus(c); setMotif(''); setMessage(null) }}>Refuser</button>
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {refus && (
        <div className="encart">
          <label className="champ">
            <span className="champ-label">Motif du refus de {refus.prenom} {refus.nom} (obligatoire)</span>
            <textarea rows={2} maxLength={1000} value={motif} onChange={(ev) => setMotif(ev.target.value)} autoFocus />
          </label>
          <div className="actions actions-droite">
            <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => setRefus(null)} disabled={envoi}>Annuler</button>
            <button type="button" className="bouton bouton-danger bouton-petit" onClick={() => decider(refus, 'reject')} disabled={envoi}>Confirmer le refus du chauffeur</button>
          </div>
        </div>
      )}
    </>
  )
}

function DetailEntreprise({ entreprise: e, onFermer, onDecision, onRecharger }) {
  const [mode, setMode] = useState(null) // null | 'valider' | 'refuser'
  const [motif, setMotif] = useState('')
  const [envoi, setEnvoi] = useState(false)
  const [erreur, setErreur] = useState(null)
  const enAttente = e.statut === 'EN_ATTENTE'

  async function confirmer() {
    if (mode === 'refuser' && !motif.trim()) {
      setErreur('Le motif du refus est obligatoire.')
      return
    }
    setErreur(null)
    setEnvoi(true)
    try {
      if (mode === 'valider') {
        const r = await api(`/admin/companies/${e.id}/validate`, { method: 'POST' })
        onDecision(r, 'entreprise validée.')
      } else {
        const r = await api(`/admin/companies/${e.id}/reject`, { method: 'POST', body: { motif } })
        onDecision(r, 'entreprise refusée.')
      }
    } catch (err) {
      setErreur(err.message)
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <div className="modale-fond" role="presentation" onClick={onFermer}>
      <div className="modale" role="dialog" aria-modal="true" aria-labelledby="titre-detail"
           onClick={(ev) => ev.stopPropagation()}>
        <div className="titre-page">
          <h2 id="titre-detail">{e.raisonSociale}</h2>
          <BadgeStatut statut={e.statut} />
        </div>

        <dl className="liste-def">
          <dt>Type</dt><dd>{LIBELLES_ROLE[e.type]}</dd>
          <dt>N° RC</dt><dd>{e.numeroRC}</dd>
          <dt>Téléphone</dt><dd>{e.telephone}</dd>
          <dt>E-mail</dt><dd>{e.email || '—'}</dd>
          <dt>Adresse</dt><dd>{e.adresse || '—'}, {e.ville}</dd>
          <dt>Inscrite le</dt><dd>{dateHeure(e.dateCreation)}</dd>
          {e.dateDecision && (<><dt>Décision</dt><dd>{dateHeure(e.dateDecision)}{e.validateur ? ` par ${e.validateur}` : ''}</dd></>)}
          {e.motifRefus && (<><dt>Motif du refus</dt><dd>{e.motifRefus}</dd></>)}
        </dl>

        <h3>Utilisateurs</h3>
        <ul className="liste-simple">
          {e.utilisateurs.map((u) => (
            <li key={u.id}>{u.nomComplet} — {u.email}{!u.actif && ' (désactivé)'}</li>
          ))}
        </ul>
        <DocumentsAdmin entreprise={e} onMaj={onRecharger} />
        {e.type === 'TRANSPORTEUR' && <FlotteAdmin entreprise={e} onMaj={onRecharger} />}

        {erreur && <Alerte>{erreur}</Alerte>}

        {mode === 'refuser' && (
          <label className="champ">
            <span className="champ-label">Motif du refus (obligatoire)</span>
            <textarea rows={3} maxLength={1000} value={motif} onChange={(ev) => setMotif(ev.target.value)} autoFocus />
          </label>
        )}
        {mode === 'valider' && <Alerte type="attention">Confirmer la validation de cette entreprise ?</Alerte>}

        <div className="actions actions-droite">
          {mode ? (
            <>
              <button type="button" className="bouton bouton-secondaire" onClick={() => { setMode(null); setErreur(null) }}
                      disabled={envoi}>Annuler</button>
              <button type="button" className={mode === 'refuser' ? 'bouton bouton-danger' : 'bouton'}
                      onClick={confirmer} disabled={envoi}>
                {envoi ? 'Envoi…' : mode === 'refuser' ? 'Confirmer le refus' : 'Confirmer la validation'}
              </button>
            </>
          ) : (
            <>
              <button type="button" className="bouton bouton-secondaire" onClick={onFermer}>Fermer</button>
              {enAttente && (
                <>
                  <button type="button" className="bouton bouton-danger" onClick={() => setMode('refuser')}>Refuser</button>
                  <button type="button" className="bouton" onClick={() => setMode('valider')}>Valider</button>
                </>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  )
}
