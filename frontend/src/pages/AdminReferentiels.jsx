import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../api/client.js'
import { Alerte, Champ, Chargement, Vide } from '../components/ui.jsx'
import AdminTypesDocuments from './AdminTypesDocuments.jsx'

const ONGLETS = [
  ['villes', 'Villes'],
  ['camions', 'Types de camion'],
  ['categories', 'Catégories de marchandises'],
  ['pieces', 'Types de pièces'],
]

/** Référentiels gérés par l'administrateur. Rien n'est supprimé : on désactive. */
export default function AdminReferentiels() {
  const [params, setParams] = useSearchParams()
  const onglet = ONGLETS.some(([k]) => k === params.get('onglet')) ? params.get('onglet') : 'villes'

  return (
    <section>
      <div className="titre-page"><h1>Référentiels</h1></div>
      <div className="onglets" role="tablist">
        {ONGLETS.map(([cle, libelle]) => (
          <button key={cle} type="button" role="tab" aria-selected={onglet === cle}
                  className={onglet === cle ? 'onglet onglet-actif' : 'onglet'}
                  onClick={() => setParams({ onglet: cle })}>
            {libelle}
          </button>
        ))}
      </div>
      <p className="note">Un élément déjà utilisé n'est jamais supprimé : il est désactivé et n'apparaît plus dans les formulaires.</p>
      {onglet === 'villes' && <OngletVilles />}
      {onglet === 'camions' && <OngletTypesCamion />}
      {onglet === 'categories' && <OngletCategories />}
      {onglet === 'pieces' && <AdminTypesDocuments integre />}
    </section>
  )
}

/** Charge une liste admin et expose recharger(). */
function useListe(chemin) {
  const [liste, setListe] = useState(null)
  const [erreur, setErreur] = useState(null)
  const recharger = useCallback(() => {
    setErreur(null)
    api(chemin).then(setListe).catch((e) => setErreur(e.message))
  }, [chemin])
  useEffect(() => {
    recharger()
  }, [recharger])
  return { liste, erreur, recharger }
}

function EtatListe({ liste, erreur, vide }) {
  if (erreur) return <Alerte titre="Chargement impossible">{erreur}</Alerte>
  if (!liste) return <Chargement />
  if (liste.length === 0) return <Vide>{vide}</Vide>
  return null
}

const Etat = ({ actif }) => <span className={`badge ${actif ? 'badge-valide' : 'badge-inactif'}`}>{actif ? 'Actif' : 'Désactivé'}</span>

// =============================================================================== villes

const VILLE_VIDE = { nom: '', latitude: '', longitude: '', actif: true }

function OngletVilles() {
  const { liste, erreur, recharger } = useListe('/admin/cities')
  const [form, setForm] = useState(VILLE_VIDE)
  const [edition, setEdition] = useState(null) // id de la ville modifiée
  const [erreurForm, setErreurForm] = useState(null)
  const [message, setMessage] = useState(null)

  async function enregistrer(e, donnees = form, id = edition) {
    e?.preventDefault()
    setErreurForm(null)
    setMessage(null)
    const corps = { ...donnees, latitude: donnees.latitude === '' ? null : Number(donnees.latitude),
      longitude: donnees.longitude === '' ? null : Number(donnees.longitude) }
    try {
      const v = await api(id ? `/admin/cities/${id}` : '/admin/cities', { method: id ? 'PUT' : 'POST', body: corps })
      setMessage(`Ville « ${v.nom} » ${id ? 'modifiée' : 'créée'}.`)
      setForm(VILLE_VIDE)
      setEdition(null)
      recharger()
    } catch (err) {
      setErreurForm(err)
    }
  }

  return (
    <>
      {message && <Alerte type="succes">{message}</Alerte>}
      <form onSubmit={enregistrer} className="formulaire formulaire-ligne" noValidate>
        <h2>{edition ? 'Modifier la ville' : 'Nouvelle ville'}</h2>
        {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
        <div className="grille-3">
          <Champ label="Nom *" erreur={erreurForm?.champ?.('nom')}>
            <input value={form.nom} maxLength={100} onChange={(e) => setForm({ ...form, nom: e.target.value })} />
          </Champ>
          <Champ label="Latitude *" erreur={erreurForm?.champ?.('latitude')} aide="Entre -90 et 90 (ex. 30.427755)">
            <input type="number" step="0.000001" value={form.latitude} onChange={(e) => setForm({ ...form, latitude: e.target.value })} />
          </Champ>
          <Champ label="Longitude *" erreur={erreurForm?.champ?.('longitude')} aide="Entre -180 et 180 (ex. -9.598107)">
            <input type="number" step="0.000001" value={form.longitude} onChange={(e) => setForm({ ...form, longitude: e.target.value })} />
          </Champ>
        </div>
        <div className="actions">
          <button type="submit" className="bouton">{edition ? 'Enregistrer' : 'Créer la ville'}</button>
          {edition && <button type="button" className="bouton bouton-secondaire" onClick={() => { setEdition(null); setForm(VILLE_VIDE); setErreurForm(null) }}>Annuler</button>}
        </div>
      </form>

      <EtatListe liste={liste} erreur={erreur} vide="Aucune ville." />
      {liste?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Nom</th><th>Latitude</th><th>Longitude</th><th>État</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {liste.map((v) => (
                <tr key={v.id} className={v.actif ? '' : 'ligne-inactive'}>
                  <td>{v.nom}</td><td>{v.latitude}</td><td>{v.longitude}</td><td><Etat actif={v.actif} /></td>
                  <td>
                    <div className="actions-ligne">
                      <button type="button" className="bouton bouton-secondaire bouton-petit"
                              onClick={() => { setEdition(v.id); setForm({ nom: v.nom, latitude: v.latitude, longitude: v.longitude, actif: v.actif }); setErreurForm(null); window.scrollTo({ top: 0, behavior: 'smooth' }) }}>
                        Modifier
                      </button>
                      <button type="button" className="bouton bouton-secondaire bouton-petit"
                              onClick={() => enregistrer(null, { ...v, actif: !v.actif }, v.id)}>
                        {v.actif ? 'Désactiver' : 'Réactiver'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

// =============================================================================== types de camion

function OngletTypesCamion() {
  const { liste, erreur, recharger } = useListe('/admin/truck-types')
  const [form, setForm] = useState({ code: '', libelle: '' })
  const [edition, setEdition] = useState(null) // type modifié (le code ne change pas)
  const [erreurForm, setErreurForm] = useState(null)
  const [message, setMessage] = useState(null)

  async function enregistrer(e) {
    e.preventDefault()
    setErreurForm(null)
    setMessage(null)
    try {
      const t = edition
        ? await api(`/admin/truck-types/${edition.id}`, { method: 'PUT', body: { libelle: form.libelle, actif: edition.actif } })
        : await api('/admin/truck-types', { method: 'POST', body: form })
      setMessage(`Type « ${t.libelle} » ${edition ? 'modifié' : 'créé'}.`)
      setForm({ code: '', libelle: '' })
      setEdition(null)
      recharger()
    } catch (err) {
      setErreurForm(err)
    }
  }

  async function basculer(t) {
    setMessage(null)
    try {
      await api(`/admin/truck-types/${t.id}`, { method: 'PUT', body: { libelle: t.libelle, actif: !t.actif } })
      recharger()
    } catch (err) {
      setMessage(null)
      setErreurForm(err)
    }
  }

  return (
    <>
      {message && <Alerte type="succes">{message}</Alerte>}
      <form onSubmit={enregistrer} className="formulaire formulaire-ligne" noValidate>
        <h2>{edition ? `Modifier « ${edition.code} »` : 'Nouveau type de camion'}</h2>
        {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
        <div className="grille-2">
          {!edition && (
            <Champ label="Code *" erreur={erreurForm?.champ?.('code')} aide="Majuscules, chiffres, _ (ex. FRIGORIFIQUE)">
              <input value={form.code} maxLength={50}
                     onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase().replace(/[^A-Z0-9_]/g, '_') })} />
            </Champ>
          )}
          <Champ label="Libellé *" erreur={erreurForm?.champ?.('libelle')}>
            <input value={form.libelle} maxLength={150} onChange={(e) => setForm({ ...form, libelle: e.target.value })} />
          </Champ>
        </div>
        <div className="actions">
          <button type="submit" className="bouton">{edition ? 'Enregistrer' : 'Créer le type'}</button>
          {edition && <button type="button" className="bouton bouton-secondaire" onClick={() => { setEdition(null); setForm({ code: '', libelle: '' }) }}>Annuler</button>}
        </div>
      </form>

      <EtatListe liste={liste} erreur={erreur} vide="Aucun type de camion." />
      {liste?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Code</th><th>Libellé</th><th>État</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {liste.map((t) => (
                <tr key={t.id} className={t.actif ? '' : 'ligne-inactive'}>
                  <td><code>{t.code}</code></td><td>{t.libelle}</td><td><Etat actif={t.actif} /></td>
                  <td>
                    <div className="actions-ligne">
                      <button type="button" className="bouton bouton-secondaire bouton-petit"
                              onClick={() => { setEdition(t); setForm({ code: t.code, libelle: t.libelle }); setErreurForm(null) }}>Modifier</button>
                      <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => basculer(t)}>
                        {t.actif ? 'Désactiver' : 'Réactiver'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

// =============================================================================== catégories

const CATEGORIE_VIDE = { libelle: '', contraintes: '', typesCamionIds: [], piecesExigeesIds: [], actif: true }

function OngletCategories() {
  const { liste, erreur, recharger } = useListe('/admin/cargo-categories')
  const [typesCamion, setTypesCamion] = useState([])
  const [pieces, setPieces] = useState([])
  const [form, setForm] = useState(CATEGORIE_VIDE)
  const [edition, setEdition] = useState(null)
  const [erreurForm, setErreurForm] = useState(null)
  const [message, setMessage] = useState(null)

  useEffect(() => {
    api('/truck-types').then(setTypesCamion).catch(() => setTypesCamion([]))
    api('/document-types?cible=MARCHANDISE').then(setPieces).catch(() => setPieces([]))
  }, [])

  const basculerId = (champ, id) => setForm({
    ...form,
    [champ]: form[champ].includes(id) ? form[champ].filter((x) => x !== id) : [...form[champ], id],
  })

  async function enregistrer(e, donnees = form, id = edition) {
    e?.preventDefault()
    setErreurForm(null)
    setMessage(null)
    try {
      const c = await api(id ? `/admin/cargo-categories/${id}` : '/admin/cargo-categories', { method: id ? 'PUT' : 'POST', body: donnees })
      setMessage(`Catégorie « ${c.libelle} » ${id ? 'modifiée' : 'créée'}.`)
      setForm(CATEGORIE_VIDE)
      setEdition(null)
      recharger()
    } catch (err) {
      setErreurForm(err)
    }
  }

  const versFormulaire = (c) => ({
    libelle: c.libelle,
    contraintes: c.contraintes ?? '',
    typesCamionIds: c.typesCamion.map((t) => t.id),
    piecesExigeesIds: c.piecesExigees.map((p) => p.id),
    actif: c.actif,
  })

  return (
    <>
      {message && <Alerte type="succes">{message}</Alerte>}
      <form onSubmit={enregistrer} className="formulaire formulaire-ligne" noValidate>
        <h2>{edition ? 'Modifier la catégorie' : 'Nouvelle catégorie'}</h2>
        {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
        <div className="grille-2">
          <Champ label="Libellé *" erreur={erreurForm?.champ?.('libelle')}>
            <input value={form.libelle} maxLength={150} onChange={(e) => setForm({ ...form, libelle: e.target.value })} />
          </Champ>
          <Champ label="Contraintes de transport" erreur={erreurForm?.champ?.('contraintes')}>
            <input value={form.contraintes} maxLength={1000} onChange={(e) => setForm({ ...form, contraintes: e.target.value })} />
          </Champ>
        </div>
        <fieldset>
          <legend>Types de camion compatibles *</legend>
          <div className="cases">
            {typesCamion.map((t) => (
              <label key={t.id} className="case">
                <input type="checkbox" checked={form.typesCamionIds.includes(t.id)} onChange={() => basculerId('typesCamionIds', t.id)} />
                {t.libelle}
              </label>
            ))}
          </div>
          {erreurForm?.champ?.('typesCamionIds') && <span className="champ-message">{erreurForm.champ('typesCamionIds')}</span>}
        </fieldset>
        <fieldset>
          <legend>Pièces exigées pour cette marchandise</legend>
          {pieces.length === 0 ? (
            <p className="note">Aucune pièce de type « Marchandise » n'est définie (onglet « Types de pièces »).</p>
          ) : (
            <div className="cases">
              {pieces.map((p) => (
                <label key={p.id} className="case">
                  <input type="checkbox" checked={form.piecesExigeesIds.includes(p.id)} onChange={() => basculerId('piecesExigeesIds', p.id)} />
                  {p.libelle}
                </label>
              ))}
            </div>
          )}
        </fieldset>
        <div className="actions">
          <button type="submit" className="bouton">{edition ? 'Enregistrer' : 'Créer la catégorie'}</button>
          {edition && <button type="button" className="bouton bouton-secondaire" onClick={() => { setEdition(null); setForm(CATEGORIE_VIDE); setErreurForm(null) }}>Annuler</button>}
        </div>
      </form>

      <EtatListe liste={liste} erreur={erreur} vide="Aucune catégorie." />
      {liste?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Catégorie</th><th>Contraintes</th><th>Camions compatibles</th><th>Pièces exigées</th><th>État</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {liste.map((c) => (
                <tr key={c.id} className={c.actif ? '' : 'ligne-inactive'}>
                  <td>{c.libelle}</td>
                  <td>{c.contraintes || '—'}</td>
                  <td>{c.typesCamion.map((t) => <div key={t.id}>{t.libelle}{!t.actif && ' (désactivé)'}</div>)}</td>
                  <td>{c.piecesExigees.length ? c.piecesExigees.map((p) => <div key={p.id}>{p.libelle}</div>) : '—'}</td>
                  <td><Etat actif={c.actif} /></td>
                  <td>
                    <div className="actions-ligne">
                      <button type="button" className="bouton bouton-secondaire bouton-petit"
                              onClick={() => { setEdition(c.id); setForm(versFormulaire(c)); setErreurForm(null); window.scrollTo({ top: 0, behavior: 'smooth' }) }}>
                        Modifier
                      </button>
                      <button type="button" className="bouton bouton-secondaire bouton-petit"
                              onClick={() => enregistrer(null, { ...versFormulaire(c), actif: !c.actif }, c.id)}>
                        {c.actif ? 'Désactiver' : 'Réactiver'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
