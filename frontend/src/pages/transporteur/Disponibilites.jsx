import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api/client.js'
import { Alerte, Champ, Chargement, Vide } from '../../components/ui.jsx'

const VIDE = { camionId: '', villeDepartId: '', villeDestinationId: '', dateDebut: '', dateFin: '', capaciteDisponibleKg: '' }
const date = (iso) => new Date(`${iso}T00:00:00`).toLocaleDateString('fr-FR')

/** Disponibilités des camions (D5) : ville de départ, destination facultative, dates, capacité. */
export default function Disponibilites() {
  const [dispos, setDispos] = useState(null)
  const [camions, setCamions] = useState([])
  const [villes, setVilles] = useState([])
  const [erreur, setErreur] = useState(null)
  const [form, setForm] = useState(VIDE)
  const [edition, setEdition] = useState(null)
  const [erreurForm, setErreurForm] = useState(null)
  const [message, setMessage] = useState(null)

  const charger = useCallback(() => {
    api('/availabilities').then(setDispos).catch((e) => setErreur(e.message))
  }, [])

  useEffect(() => {
    charger()
    api('/trucks').then(setCamions).catch(() => {})
    api('/cities').then(setVilles).catch(() => {})
  }, [charger])

  const maj = (champ) => (e) => {
    const valeur = e.target.value
    const suite = { ...form, [champ]: valeur }
    // Choisir un camion propose sa capacité et sa ville actuelle.
    if (champ === 'camionId' && !edition) {
      const c = camions.find((x) => String(x.id) === valeur)
      if (c) Object.assign(suite, { capaciteDisponibleKg: c.capaciteKg, villeDepartId: c.villeActuelle.id })
    }
    setForm(suite)
  }
  const err = (champ) => erreurForm?.champ?.(champ)
  const camionsActifs = camions.filter((c) => c.etat === 'ACTIF' || String(c.id) === String(form.camionId))

  async function enregistrer(e) {
    e.preventDefault()
    setErreurForm(null)
    setMessage(null)
    const id = (v) => (v === '' ? null : Number(v))
    const corps = {
      camionId: id(form.camionId), villeDepartId: id(form.villeDepartId), villeDestinationId: id(form.villeDestinationId),
      dateDebut: form.dateDebut || null, dateFin: form.dateFin || null,
      capaciteDisponibleKg: form.capaciteDisponibleKg === '' ? null : Number(form.capaciteDisponibleKg),
    }
    try {
      await api(edition ? `/availabilities/${edition}` : '/availabilities', { method: edition ? 'PUT' : 'POST', body: corps })
      setMessage(edition ? 'Disponibilité modifiée.' : 'Disponibilité publiée.')
      setForm(VIDE)
      setEdition(null)
      charger()
    } catch (err2) {
      setErreurForm(err2)
    }
  }

  async function supprimer(d) {
    if (!window.confirm(`Supprimer la disponibilité du camion ${d.immatriculation} ?`)) return
    try {
      await api(`/availabilities/${d.id}`, { method: 'DELETE' })
      setMessage('Disponibilité supprimée.')
      charger()
    } catch (e) {
      setErreur(e.message)
    }
  }

  function modifier(d) {
    setEdition(d.id)
    setForm({ camionId: d.camionId, villeDepartId: d.villeDepart.id, villeDestinationId: d.villeDestination?.id ?? '',
      dateDebut: d.dateDebut, dateFin: d.dateFin, capaciteDisponibleKg: d.capaciteDisponibleKg })
    setErreurForm(null)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <section>
      <div className="titre-page"><h1>Mes disponibilités</h1></div>
      {message && <Alerte type="succes">{message}</Alerte>}

      {camions.length === 0 ? (
        <Alerte type="info">Ajoutez d'abord un camion (menu « Camions ») pour publier une disponibilité.</Alerte>
      ) : (
        <form onSubmit={enregistrer} className="formulaire formulaire-ligne" noValidate>
          <h2>{edition ? 'Modifier la disponibilité' : 'Publier une disponibilité'}</h2>
          {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
          <div className="grille-3">
            <Champ label="Camion *" erreur={err('camionId')}>
              <select value={form.camionId} onChange={maj('camionId')} disabled={Boolean(edition)}>
                <option value="">— Choisir —</option>
                {camionsActifs.map((c) => <option key={c.id} value={c.id}>{c.immatriculation} — {c.typeCamion.libelle}</option>)}
              </select>
            </Champ>
            <Champ label="Ville de départ *" erreur={err('villeDepartId')}>
              <select value={form.villeDepartId} onChange={maj('villeDepartId')}>
                <option value="">— Choisir —</option>
                {villes.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
              </select>
            </Champ>
            <Champ label="Destination souhaitée" erreur={err('villeDestinationId')} aide="Facultative">
              <select value={form.villeDestinationId} onChange={maj('villeDestinationId')}>
                <option value="">Toutes destinations</option>
                {villes.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
              </select>
            </Champ>
            <Champ label="Du *" erreur={err('dateDebut')}><input type="date" value={form.dateDebut} onChange={maj('dateDebut')} /></Champ>
            <Champ label="Au *" erreur={err('dateFin')}><input type="date" value={form.dateFin} onChange={maj('dateFin')} /></Champ>
            <Champ label="Capacité disponible (kg) *" erreur={err('capaciteDisponibleKg')}>
              <input type="number" min="0" step="0.01" value={form.capaciteDisponibleKg} onChange={maj('capaciteDisponibleKg')} />
            </Champ>
          </div>
          <div className="actions">
            <button type="submit" className="bouton">{edition ? 'Enregistrer' : 'Publier'}</button>
            {edition && <button type="button" className="bouton bouton-secondaire" onClick={() => { setEdition(null); setForm(VIDE); setErreurForm(null) }}>Annuler</button>}
          </div>
        </form>
      )}

      {erreur && <Alerte titre="Erreur">{erreur}</Alerte>}
      {!dispos && !erreur && <Chargement />}
      {dispos?.length === 0 && <Vide>Aucune disponibilité publiée.</Vide>}
      {dispos?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Camion</th><th>Trajet</th><th>Période</th><th>Capacité</th><th>État</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {dispos.map((d) => (
                <tr key={d.id} className={d.expiree ? 'ligne-inactive' : ''}>
                  <td><strong>{d.immatriculation}</strong></td>
                  <td>{d.villeDepart.libelle} → {d.villeDestination?.libelle ?? 'toutes destinations'}</td>
                  <td className="nowrap">{date(d.dateDebut)} – {date(d.dateFin)}</td>
                  <td className="nowrap">{Number(d.capaciteDisponibleKg).toLocaleString('fr-FR')} kg</td>
                  <td>{d.expiree ? <span className="badge badge-inactif">Terminée</span> : <span className="badge badge-valide">En cours</span>}</td>
                  <td>
                    <div className="actions-ligne">
                      {!d.expiree && <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => modifier(d)}>Modifier</button>}
                      <button type="button" className="bouton bouton-danger bouton-petit" onClick={() => supprimer(d)}>Supprimer</button>
                    </div>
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
