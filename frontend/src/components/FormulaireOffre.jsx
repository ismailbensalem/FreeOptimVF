import { useState } from 'react'
import { api } from '../api/client.js'
import { Alerte, Champ } from './ui.jsx'

/** Envoi d'une offre par le transporteur : camion compatible, prix, commentaire. */
export default function FormulaireOffre({ demande, camions, onEnvoyee }) {
  const [camionId, setCamionId] = useState(camions[0]?.camionId ?? '')
  const [prix, setPrix] = useState('')
  const [commentaire, setCommentaire] = useState('')
  const [erreur, setErreur] = useState(null)
  const [envoi, setEnvoi] = useState(false)

  if (camions.length === 0) {
    return <Alerte type="info">Aucun de vos camions n'est compatible : voir le détail des critères ci-dessous.</Alerte>
  }

  async function envoyer(e) {
    e.preventDefault()
    setErreur(null)
    setEnvoi(true)
    try {
      await api(`/transport-requests/${demande.id}/offers`, {
        method: 'POST',
        body: { camionId: Number(camionId), prix: prix === '' ? null : Number(prix), commentaire },
      })
      onEnvoyee(`Offre envoyée pour « ${demande.descriptionMarchandise} ». Le chargeur va la comparer aux autres.`)
    } catch (err) {
      setErreur(err)
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <form className="encart" onSubmit={envoyer} noValidate>
      <h3 className="titre-encart">Proposer un prix</h3>
      {erreur && (
        <Alerte titre="Offre refusée">
          {erreur.message}
          {erreur.details?.length > 0 && !erreur.champ('prix') && (
            <ul>{erreur.details.map((d) => <li key={d.champ}>{d.message}</li>)}</ul>
          )}
        </Alerte>
      )}
      <div className="grille-3">
        <Champ label="Camion proposé *">
          <select value={camionId} onChange={(e) => setCamionId(e.target.value)}>
            {camions.map((c) => <option key={c.camionId} value={c.camionId}>{c.immatriculation} — {c.typeCamion}</option>)}
          </select>
        </Champ>
        <Champ label="Prix (MAD) *" erreur={erreur?.champ?.('prix')}>
          <input type="number" min="0" step="0.01" value={prix} onChange={(e) => setPrix(e.target.value)} />
        </Champ>
        <Champ label="Commentaire" erreur={erreur?.champ?.('commentaire')}>
          <input value={commentaire} maxLength={1000} onChange={(e) => setCommentaire(e.target.value)} placeholder="ex. départ tôt le matin" />
        </Champ>
      </div>
      <div className="actions"><button type="submit" className="bouton" disabled={envoi || !prix}>{envoi ? 'Envoi…' : "Envoyer l'offre"}</button></div>
    </form>
  )
}
