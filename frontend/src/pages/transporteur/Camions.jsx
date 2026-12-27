import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api/client.js'
import PiecesJustificatives from '../../components/PiecesJustificatives.jsx'
import { Alerte, Champ, Chargement, Vide } from '../../components/ui.jsx'

const VIDE = { immatriculation: '', typeCamionId: '', capaciteKg: '', volumeM3: '', villeActuelleId: '', etat: 'ACTIF' }
const nombre = (v) => Number(v).toLocaleString('fr-FR')

/** Camions du transporteur connecté : liste, ajout, modification, pièces de chaque camion. */
export default function Camions() {
  const [camions, setCamions] = useState(null)
  const [types, setTypes] = useState([])
  const [villes, setVilles] = useState([])
  const [erreur, setErreur] = useState(null)
  const [form, setForm] = useState(VIDE)
  const [edition, setEdition] = useState(null)
  const [erreurForm, setErreurForm] = useState(null)
  const [message, setMessage] = useState(null)
  const [ouvert, setOuvert] = useState(null) // camion dont les pièces sont affichées

  const charger = useCallback(() => {
    api('/trucks').then(setCamions).catch((e) => setErreur(e.message))
  }, [])

  useEffect(() => {
    charger()
    api('/truck-types').then(setTypes).catch(() => {})
    api('/cities').then(setVilles).catch(() => {})
  }, [charger])

  const maj = (champ) => (e) => setForm({ ...form, [champ]: e.target.value })

  async function enregistrer(e) {
    e.preventDefault()
    setErreurForm(null)
    setMessage(null)
    const corps = {
      ...form,
      typeCamionId: form.typeCamionId ? Number(form.typeCamionId) : null,
      villeActuelleId: form.villeActuelleId ? Number(form.villeActuelleId) : null,
      capaciteKg: form.capaciteKg === '' ? null : Number(form.capaciteKg),
      volumeM3: form.volumeM3 === '' ? null : Number(form.volumeM3),
    }
    try {
      const c = await api(edition ? `/trucks/${edition}` : '/trucks', { method: edition ? 'PUT' : 'POST', body: corps })
      setMessage(`Camion ${c.immatriculation} ${edition ? 'modifié' : 'ajouté'}.`)
      setForm(VIDE)
      setEdition(null)
      charger()
    } catch (err) {
      setErreurForm(err)
    }
  }

  function modifier(c) {
    setEdition(c.id)
    setForm({ immatriculation: c.immatriculation, typeCamionId: c.typeCamion.id, capaciteKg: c.capaciteKg,
      volumeM3: c.volumeM3, villeActuelleId: c.villeActuelle.id, etat: c.etat })
    setErreurForm(null)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const err = (champ) => erreurForm?.champ?.(champ)

  return (
    <section>
      <div className="titre-page"><h1>Mes camions</h1></div>
      {message && <Alerte type="succes">{message}</Alerte>}

      <form onSubmit={enregistrer} className="formulaire formulaire-ligne" noValidate>
        <h2>{edition ? 'Modifier le camion' : 'Ajouter un camion'}</h2>
        {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
        <div className="grille-3">
          <Champ label="Immatriculation *" erreur={err('immatriculation')}>
            <input value={form.immatriculation} maxLength={20} onChange={maj('immatriculation')} placeholder="12345-A-6" />
          </Champ>
          <Champ label="Type de camion *" erreur={err('typeCamionId')}>
            <select value={form.typeCamionId} onChange={maj('typeCamionId')}>
              <option value="">— Choisir —</option>
              {types.map((t) => <option key={t.id} value={t.id}>{t.libelle}</option>)}
            </select>
          </Champ>
          <Champ label="Ville actuelle *" erreur={err('villeActuelleId')}>
            <select value={form.villeActuelleId} onChange={maj('villeActuelleId')}>
              <option value="">— Choisir —</option>
              {villes.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
            </select>
          </Champ>
          <Champ label="Capacité utile (kg) *" erreur={err('capaciteKg')}>
            <input type="number" min="0" step="0.01" value={form.capaciteKg} onChange={maj('capaciteKg')} />
          </Champ>
          <Champ label="Volume (m³) *" erreur={err('volumeM3')}>
            <input type="number" min="0" step="0.01" value={form.volumeM3} onChange={maj('volumeM3')} />
          </Champ>
          <Champ label="État" erreur={err('etat')}>
            <select value={form.etat} onChange={maj('etat')}>
              <option value="ACTIF">Actif</option>
              <option value="INDISPONIBLE">Indisponible</option>
            </select>
          </Champ>
        </div>
        <div className="actions">
          <button type="submit" className="bouton">{edition ? 'Enregistrer' : 'Ajouter le camion'}</button>
          {edition && <button type="button" className="bouton bouton-secondaire" onClick={() => { setEdition(null); setForm(VIDE); setErreurForm(null) }}>Annuler</button>}
        </div>
      </form>

      {erreur && <Alerte titre="Chargement impossible">{erreur}</Alerte>}
      {!camions && !erreur && <Chargement />}
      {camions?.length === 0 && <Vide>Aucun camion enregistré.</Vide>}
      {camions?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Immatriculation</th><th>Type</th><th>Capacité</th><th>Volume</th><th>Ville</th><th>État</th><th>Pièces</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {camions.map((c) => (
                <tr key={c.id} className={c.etat === 'ACTIF' ? '' : 'ligne-inactive'}>
                  <td><strong>{c.immatriculation}</strong></td>
                  <td>{c.typeCamion.libelle}</td>
                  <td className="nowrap">{nombre(c.capaciteKg)} kg</td>
                  <td className="nowrap">{nombre(c.volumeM3)} m³</td>
                  <td>{c.villeActuelle.libelle}</td>
                  <td><span className={`badge ${c.etat === 'ACTIF' ? 'badge-valide' : 'badge-inactif'}`}>{c.etat === 'ACTIF' ? 'Actif' : 'Indisponible'}</span></td>
                  <td>{c.piecesObligatoiresManquantes.length
                    ? <span className="badge badge-en_attente" title={c.piecesObligatoiresManquantes.join(', ')}>{c.piecesObligatoiresManquantes.length} manquante(s)</span>
                    : <span className="note">Complètes</span>}</td>
                  <td>
                    <div className="actions-ligne">
                      <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => modifier(c)}>Modifier</button>
                      <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => setOuvert(ouvert === c.id ? null : c.id)}>
                        {ouvert === c.id ? 'Masquer les pièces' : 'Pièces'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {ouvert && (
        <PiecesJustificatives key={ouvert} cible="CAMION" camionId={ouvert} onChange={charger}
                              titre={`Pièces du camion ${camions?.find((c) => c.id === ouvert)?.immatriculation ?? ''}`} />
      )}
    </section>
  )
}
