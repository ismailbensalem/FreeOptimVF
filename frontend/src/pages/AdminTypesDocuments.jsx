import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client.js'
import { Alerte, Champ, Chargement, Vide } from '../components/ui.jsx'

const CIBLES = {
  ENTREPRISE: 'Entreprise',
  CHAUFFEUR: 'Chauffeur',
  CAMION: 'Camion',
  MARCHANDISE: 'Marchandise',
}
const VIDE = { code: '', libelle: '', cible: 'ENTREPRISE', obligatoire: false }

/** Référentiel paramétrable des pièces justificatives (décision D9). */
export default function AdminTypesDocuments({ integre = false }) {
  const [types, setTypes] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [form, setForm] = useState(VIDE)
  const [erreurForm, setErreurForm] = useState(null)
  const [envoi, setEnvoi] = useState(false)
  const [message, setMessage] = useState(null)

  const charger = useCallback(() => {
    setErreur(null)
    api('/admin/document-types').then(setTypes).catch((e) => setErreur(e.message))
  }, [])

  useEffect(() => {
    charger()
  }, [charger])

  async function creer(e) {
    e.preventDefault()
    setErreurForm(null)
    setMessage(null)
    setEnvoi(true)
    try {
      const t = await api('/admin/document-types', { method: 'POST', body: form })
      setForm(VIDE)
      setMessage(`Type « ${t.libelle} » créé.`)
      charger()
    } catch (err) {
      setErreurForm(err)
    } finally {
      setEnvoi(false)
    }
  }

  async function modifier(t, changements) {
    setMessage(null)
    try {
      await api(`/admin/document-types/${t.id}`, {
        method: 'PUT',
        body: { libelle: t.libelle, obligatoire: t.obligatoire, actif: t.actif, ...changements },
      })
      charger()
    } catch (err) {
      setErreur(err.message)
    }
  }

  return (
    <section>
      {!integre && <div className="titre-page"><h1>Types de pièces justificatives</h1></div>}
      <Alerte type="info">
        La liste officielle des pièces exigées (entreprise, chauffeur, camion, marchandise) doit être confirmée par
        l'encadrant. N'ajoutez ici que des pièces validées.
      </Alerte>
      {message && <Alerte type="succes">{message}</Alerte>}

      <form onSubmit={creer} className="formulaire formulaire-ligne" noValidate>
        <h2>Nouveau type</h2>
        {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
        <div className="grille-2">
          <Champ label="Code *" erreur={erreurForm?.champ?.('code')} aide="Majuscules, chiffres, _ (ex. REGISTRE_COMMERCE)">
            <input value={form.code} maxLength={50}
                   onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase().replace(/[^A-Z0-9_]/g, '_') })} />
          </Champ>
          <Champ label="Libellé *" erreur={erreurForm?.champ?.('libelle')}>
            <input value={form.libelle} maxLength={150} onChange={(e) => setForm({ ...form, libelle: e.target.value })} />
          </Champ>
          <Champ label="Concerne *" erreur={erreurForm?.champ?.('cible')}>
            <select value={form.cible} onChange={(e) => setForm({ ...form, cible: e.target.value })}>
              {Object.entries(CIBLES).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
          </Champ>
          <label className="case">
            <input type="checkbox" checked={form.obligatoire} onChange={(e) => setForm({ ...form, obligatoire: e.target.checked })} />
            Pièce obligatoire
          </label>
        </div>
        <div>
          <button type="submit" className="bouton" disabled={envoi}>{envoi ? 'Création…' : 'Créer le type'}</button>
        </div>
      </form>

      {erreur && <Alerte titre="Erreur">{erreur}</Alerte>}
      {!types && !erreur && <Chargement />}
      {types && types.length === 0 && <Vide>Aucun type de pièce n'est encore défini.</Vide>}
      {types && types.length > 0 && (
        <div className="tableau-conteneur espace-haut">
          <table className="tableau">
            <thead>
              <tr><th>Code</th><th>Libellé</th><th>Concerne</th><th>Obligatoire</th><th>État</th><th><span className="sr-only">Actions</span></th></tr>
            </thead>
            <tbody>
              {types.map((t) => (
                <tr key={t.id} className={t.actif ? '' : 'ligne-inactive'}>
                  <td><code>{t.code}</code></td>
                  <td>{t.libelle}</td>
                  <td>{CIBLES[t.cible]}{t.cible !== 'ENTREPRISE' && <div className="note">dépôt aux prochains lots</div>}</td>
                  <td>
                    <label className="case">
                      <input type="checkbox" checked={t.obligatoire} onChange={(e) => modifier(t, { obligatoire: e.target.checked })}
                             aria-label={`${t.libelle} obligatoire`} />
                      {t.obligatoire ? 'Oui' : 'Non'}
                    </label>
                  </td>
                  <td>{t.actif ? 'Actif' : 'Désactivé'}</td>
                  <td>
                    <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => modifier(t, { actif: !t.actif })}>
                      {t.actif ? 'Désactiver' : 'Réactiver'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
