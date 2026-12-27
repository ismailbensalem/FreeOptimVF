import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api/client.js'
import PiecesJustificatives from '../../components/PiecesJustificatives.jsx'
import { Alerte, BadgeStatut, Champ, Chargement, Vide } from '../../components/ui.jsx'

const VIDE = { nom: '', prenom: '', numeroIdentite: '', numeroPermis: '', categoriePermis: '', expirationPermis: '' }
const date = (iso) => new Date(`${iso}T00:00:00`).toLocaleDateString('fr-FR')

/** Chauffeurs du transporteur (fiches sans compte, D4), vérifiés par l'administrateur. */
export default function Chauffeurs() {
  const [chauffeurs, setChauffeurs] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [form, setForm] = useState(VIDE)
  const [edition, setEdition] = useState(null)
  const [erreurForm, setErreurForm] = useState(null)
  const [message, setMessage] = useState(null)
  const [ouvert, setOuvert] = useState(null)

  const charger = useCallback(() => {
    api('/drivers').then(setChauffeurs).catch((e) => setErreur(e.message))
  }, [])

  useEffect(() => {
    charger()
  }, [charger])

  const maj = (champ) => (e) => setForm({ ...form, [champ]: e.target.value })
  const err = (champ) => erreurForm?.champ?.(champ)

  async function enregistrer(e) {
    e.preventDefault()
    setErreurForm(null)
    setMessage(null)
    try {
      const c = await api(edition ? `/drivers/${edition}` : '/drivers', {
        method: edition ? 'PUT' : 'POST',
        body: { ...form, expirationPermis: form.expirationPermis || null },
      })
      setMessage(c.statut === 'EN_ATTENTE' && edition
        ? `${c.prenom} ${c.nom} : fiche modifiée, à nouveau en attente de vérification.`
        : `${c.prenom} ${c.nom} : fiche ${edition ? 'modifiée' : 'enregistrée'}.`)
      setForm(VIDE)
      setEdition(null)
      charger()
    } catch (err2) {
      setErreurForm(err2)
    }
  }

  function modifier(c) {
    setEdition(c.id)
    setForm({ nom: c.nom, prenom: c.prenom, numeroIdentite: c.numeroIdentite, numeroPermis: c.numeroPermis,
      categoriePermis: c.categoriePermis, expirationPermis: c.expirationPermis })
    setErreurForm(null)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <section>
      <div className="titre-page"><h1>Mes chauffeurs</h1></div>
      <p className="note">Chaque chauffeur est vérifié par un administrateur (identité et permis). Modifier l'identité ou le permis d'un chauffeur déjà vérifié le remet en attente.</p>
      {message && <Alerte type="succes">{message}</Alerte>}

      <form onSubmit={enregistrer} className="formulaire formulaire-ligne" noValidate>
        <h2>{edition ? 'Modifier la fiche' : 'Ajouter un chauffeur'}</h2>
        {erreurForm && !erreurForm.details?.length && <Alerte>{erreurForm.message}</Alerte>}
        <div className="grille-3">
          <Champ label="Prénom *" erreur={err('prenom')}><input value={form.prenom} maxLength={100} onChange={maj('prenom')} /></Champ>
          <Champ label="Nom *" erreur={err('nom')}><input value={form.nom} maxLength={100} onChange={maj('nom')} /></Champ>
          <Champ label="N° d'identité (CIN) *" erreur={err('numeroIdentite')}><input value={form.numeroIdentite} maxLength={30} onChange={maj('numeroIdentite')} /></Champ>
          <Champ label="N° de permis *" erreur={err('numeroPermis')}><input value={form.numeroPermis} maxLength={30} onChange={maj('numeroPermis')} /></Champ>
          <Champ label="Catégorie du permis *" erreur={err('categoriePermis')} aide="ex. C, CE"><input value={form.categoriePermis} maxLength={10} onChange={maj('categoriePermis')} /></Champ>
          <Champ label="Expiration du permis *" erreur={err('expirationPermis')}><input type="date" value={form.expirationPermis} onChange={maj('expirationPermis')} /></Champ>
        </div>
        <div className="actions">
          <button type="submit" className="bouton">{edition ? 'Enregistrer' : 'Ajouter le chauffeur'}</button>
          {edition && <button type="button" className="bouton bouton-secondaire" onClick={() => { setEdition(null); setForm(VIDE); setErreurForm(null) }}>Annuler</button>}
        </div>
      </form>

      {erreur && <Alerte titre="Chargement impossible">{erreur}</Alerte>}
      {!chauffeurs && !erreur && <Chargement />}
      {chauffeurs?.length === 0 && <Vide>Aucun chauffeur enregistré.</Vide>}
      {chauffeurs?.length > 0 && (
        <div className="tableau-conteneur">
          <table className="tableau">
            <thead><tr><th>Chauffeur</th><th>Permis</th><th>Expiration</th><th>Vérification</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {chauffeurs.map((c) => (
                <tr key={c.id}>
                  <td><strong>{c.prenom} {c.nom}</strong><div className="note">CIN {c.numeroIdentite}</div></td>
                  <td>{c.numeroPermis}<div className="note">Catégorie {c.categoriePermis}</div></td>
                  <td className="nowrap">{date(c.expirationPermis)}{c.permisExpire && <div><span className="badge badge-refuse">Expiré</span></div>}</td>
                  <td><BadgeStatut statut={c.statut} />{c.motif && <div className="note">Motif : {c.motif}</div>}</td>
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
        <PiecesJustificatives key={ouvert} cible="CHAUFFEUR" chauffeurId={ouvert} onChange={charger}
                              titre={`Pièces de ${(() => { const c = chauffeurs?.find((x) => x.id === ouvert); return c ? `${c.prenom} ${c.nom}` : '' })()}`} />
      )}
    </section>
  )
}
