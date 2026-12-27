import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client.js'
import { BadgeDemande, dateFr, kg, LIBELLES_STATUT_DEMANDE } from '../components/demandes.jsx'
import { Alerte, Chargement, Vide } from '../components/ui.jsx'

const TAILLE = 20

/** Supervision de toutes les demandes de transport par l'administrateur. */
export default function AdminDemandes() {
  const [statut, setStatut] = useState('')
  const [page, setPage] = useState(0)
  const [donnees, setDonnees] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [message, setMessage] = useState(null)

  const charger = useCallback(() => {
    setErreur(null)
    const filtre = statut ? `statut=${statut}&` : ''
    api(`/admin/transport-requests?${filtre}page=${page}&size=${TAILLE}`).then(setDonnees).catch((e) => setErreur(e.message))
  }, [statut, page])

  useEffect(() => {
    charger()
  }, [charger])

  async function expirer() {
    try {
      const r = await api('/admin/transport-requests/expire', { method: 'POST' })
      setMessage(`${r.expirees} demande(s) expirée(s). (Le traitement automatique tourne aussi toutes les 15 minutes.)`)
      charger()
    } catch (e) {
      setErreur(e.message)
    }
  }

  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / TAILLE)) : 1

  return (
    <section>
      <div className="titre-page">
        <h1>Demandes de transport</h1>
        <button type="button" className="bouton bouton-secondaire" onClick={expirer}>Lancer l'expiration maintenant</button>
      </div>
      <div className="onglets" role="tablist">
        {[['', 'Toutes'], ...Object.entries(LIBELLES_STATUT_DEMANDE)].map(([v, l]) => (
          <button key={v} type="button" role="tab" aria-selected={statut === v}
                  className={statut === v ? 'onglet onglet-actif' : 'onglet'} onClick={() => { setStatut(v); setPage(0) }}>
            {l}
          </button>
        ))}
      </div>
      {message && <Alerte type="info">{message}</Alerte>}
      {erreur && <Alerte titre="Erreur">{erreur}</Alerte>}
      {!donnees && !erreur && <Chargement />}
      {donnees?.items.length === 0 && <Vide>Aucune demande.</Vide>}
      {donnees?.items.length > 0 && (
        <>
          <div className="tableau-conteneur">
            <table className="tableau">
              <thead><tr><th>Chargeur</th><th>Marchandise</th><th>Trajet</th><th>Chargement</th><th>Poids</th><th>Statut</th></tr></thead>
              <tbody>
                {donnees.items.map((d) => (
                  <tr key={d.id}>
                    <td>{d.entreprise.libelle}</td>
                    <td>{d.descriptionMarchandise}<div className="note">{d.categorie.libelle}</div></td>
                    <td>{d.villeDepart.libelle} → {d.villeArrivee.libelle}</td>
                    <td className="nowrap">{dateFr(d.dateChargement)}</td>
                    <td className="nowrap">{kg(d.poidsKg)}</td>
                    <td><BadgeDemande statut={d.statut} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="pagination">
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</button>
            <span>Page {page + 1} / {pages} — {donnees.total} demande(s)</span>
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Suivant</button>
          </div>
        </>
      )}
    </section>
  )
}
