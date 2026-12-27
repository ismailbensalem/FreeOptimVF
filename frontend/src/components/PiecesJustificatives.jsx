import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api/client.js'
import { TableauDocuments } from './documents.jsx'
import { Alerte, BadgeStatut, Chargement, Vide } from './ui.jsx'

const TAILLE_MAX_MO = 5
const EXTENSIONS = '.pdf,.jpg,.jpeg,.png'

/**
 * Pièces justificatives attendues pour une cible et dépôt.
 * - cible ENTREPRISE (par défaut) : pièces de l'entreprise connectée ;
 * - cible CAMION + camionId, ou CHAUFFEUR + chauffeurId : pièces d'un camion ou d'un chauffeur.
 */
export default function PiecesJustificatives({ cible = 'ENTREPRISE', camionId, chauffeurId, titre = 'Mes pièces justificatives', onChange }) {
  const [types, setTypes] = useState(null)
  const [documents, setDocuments] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [message, setMessage] = useState(null)

  const charger = useCallback(async () => {
    setErreur(null)
    try {
      const [t, d] = await Promise.all([api(`/document-types?cible=${cible}`), api('/documents')])
      setTypes(t)
      // On ne garde que les pièces de la cible affichée.
      setDocuments(d.filter((doc) => doc.cible === cible
        && (cible !== 'CAMION' || doc.camionId === camionId)
        && (cible !== 'CHAUFFEUR' || doc.chauffeurId === chauffeurId)))
    } catch (e) {
      setErreur(e.message)
    }
  }, [cible, camionId, chauffeurId])

  useEffect(() => {
    charger()
  }, [charger])

  const dernierParType = {}
  for (const d of documents ?? []) if (!dernierParType[d.typeDocumentId]) dernierParType[d.typeDocumentId] = d

  const champsCible = cible === 'CAMION' ? { camionId } : cible === 'CHAUFFEUR' ? { chauffeurId } : {}

  return (
    <article className={cible === 'ENTREPRISE' ? 'carte' : 'encart'}>
      <h2 className={cible === 'ENTREPRISE' ? '' : 'titre-encart'}>{titre}</h2>
      {cible === 'ENTREPRISE' && (
        <p className="note">PDF, JPEG ou PNG, {TAILLE_MAX_MO} Mo maximum. Chaque pièce est vérifiée par un administrateur.</p>
      )}
      {erreur && <Alerte titre="Chargement impossible">{erreur}</Alerte>}
      {message && <Alerte type={message.type}>{message.texte}</Alerte>}
      {!erreur && (types === null || documents === null) && <Chargement />}

      {types && types.length === 0 && (
        <Vide>Aucune pièce n'est demandée pour le moment : la liste sera publiée par l'administrateur.</Vide>
      )}

      {types && types.length > 0 && (
        <ul className="liste-pieces">
          {types.map((t) => (
            <LignePiece key={t.id} type={t} dernier={dernierParType[t.id]} champsCible={champsCible}
                        onDepose={(nom) => { setMessage({ type: 'succes', texte: `${nom} déposé : en attente de vérification.` }); charger(); onChange?.() }}
                        onErreur={(texte) => setMessage({ type: 'erreur', texte })} />
          ))}
        </ul>
      )}

      {documents && documents.length > 0 && (
        <>
          <h3>Historique des dépôts</h3>
          <TableauDocuments documents={documents} onErreur={(texte) => setMessage({ type: 'erreur', texte })} />
        </>
      )}
    </article>
  )
}

function LignePiece({ type, dernier, champsCible, onDepose, onErreur }) {
  const champ = useRef(null)
  const [envoi, setEnvoi] = useState(false)

  async function choisir(e) {
    const fichier = e.target.files?.[0]
    e.target.value = ''
    if (!fichier) return
    if (fichier.size > TAILLE_MAX_MO * 1024 * 1024) {
      onErreur(`« ${fichier.name} » dépasse ${TAILLE_MAX_MO} Mo.`)
      return
    }
    const formulaire = new FormData()
    formulaire.append('typeDocumentId', type.id)
    for (const [cle, valeur] of Object.entries(champsCible)) formulaire.append(cle, valeur)
    formulaire.append('fichier', fichier)
    setEnvoi(true)
    try {
      await api('/documents', { method: 'POST', body: formulaire })
      onDepose(fichier.name)
    } catch (err) {
      onErreur(err.message)
    } finally {
      setEnvoi(false)
    }
  }

  const peutDeposer = !dernier || dernier.statut === 'REFUSE'
  return (
    <li className="piece">
      <div>
        <strong>{type.libelle}</strong>
        {type.obligatoire && <span className="badge badge-obligatoire">Obligatoire</span>}
        <div className="note">
          {dernier ? <>Dernier dépôt : <BadgeStatut statut={dernier.statut} />{dernier.motif && ` — ${dernier.motif}`}</> : 'Non déposée'}
        </div>
      </div>
      <input ref={champ} type="file" accept={EXTENSIONS} onChange={choisir} hidden />
      <button type="button" className={peutDeposer ? 'bouton bouton-petit' : 'bouton bouton-secondaire bouton-petit'}
              onClick={() => champ.current.click()} disabled={envoi}>
        {envoi ? 'Envoi…' : dernier ? 'Déposer une nouvelle version' : 'Déposer'}
      </button>
    </li>
  )
}
