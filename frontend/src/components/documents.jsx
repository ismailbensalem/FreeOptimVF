import { useState } from 'react'
import { telecharger } from '../api/client.js'
import { BadgeStatut, dateHeure } from './ui.jsx'

/** Taille lisible : 1,2 Mo, 350 Ko… */
export function taille(octets) {
  if (octets >= 1024 * 1024) return `${(octets / (1024 * 1024)).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} Mo`
  return `${Math.max(1, Math.round(octets / 1024))} Ko`
}

/** Bouton de téléchargement d'un document protégé (le jeton est envoyé par le client API). */
export function BoutonTelecharger({ document: d, onErreur }) {
  const [encours, setEncours] = useState(false)
  async function cliquer() {
    setEncours(true)
    try {
      await telecharger(`/documents/${d.id}/file`, d.nomOriginal)
    } catch (e) {
      onErreur?.(e.message)
    } finally {
      setEncours(false)
    }
  }
  return (
    <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={cliquer} disabled={encours}
            aria-label={`Télécharger ${d.nomOriginal}`}>
      {encours ? '…' : 'Télécharger'}
    </button>
  )
}

/** Tableau de documents ; « actions » permet d'ajouter des boutons par ligne (ex. valider/refuser pour l'admin). */
export function TableauDocuments({ documents, actions, onErreur }) {
  return (
    <div className="tableau-conteneur">
      <table className="tableau">
        <thead>
          <tr>
            <th>Pièce</th>
            <th>Fichier</th>
            <th>Déposé le</th>
            <th>Statut</th>
            <th><span className="sr-only">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          {documents.map((d) => (
            <tr key={d.id}>
              <td>
                {d.typeLibelle}
                {d.camionImmatriculation && <div className="note">Camion {d.camionImmatriculation}</div>}
                {d.chauffeurNom && <div className="note">Chauffeur {d.chauffeurNom}</div>}
              </td>
              <td>
                {d.nomOriginal}
                <span className="note"> · {taille(d.tailleOctets)}</span>
              </td>
              <td className="nowrap">{dateHeure(d.dateDepot)}</td>
              <td>
                <BadgeStatut statut={d.statut} />
                {d.motif && <div className="note">Motif : {d.motif}</div>}
              </td>
              <td>
                <div className="actions-ligne">
                  <BoutonTelecharger document={d} onErreur={onErreur} />
                  {actions?.(d)}
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
