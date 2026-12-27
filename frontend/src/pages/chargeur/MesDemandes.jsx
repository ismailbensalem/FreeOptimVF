import { Fragment, useCallback, useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { api } from '../../api/client.js'
import OffresDemande from '../../components/OffresDemande.jsx'
import { BadgeDemande, dateFr, kg, LIBELLES_STATUT_DEMANDE } from '../../components/demandes.jsx'
import { Alerte, Chargement, dateHeure, Vide } from '../../components/ui.jsx'

const TAILLE = 20

/** Demandes de transport du chargeur : suivi, modification (tant que publiée), annulation (D7). */
export default function MesDemandes() {
  const location = useLocation()
  const [statut, setStatut] = useState('')
  const [page, setPage] = useState(0)
  const [donnees, setDonnees] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [message, setMessage] = useState(location.state?.message ?? null)
  const [ouverte, setOuverte] = useState(null)

  const charger = useCallback(() => {
    setErreur(null)
    const filtre = statut ? `statut=${statut}&` : ''
    api(`/transport-requests?${filtre}page=${page}&size=${TAILLE}`).then(setDonnees).catch((e) => setErreur(e.message))
  }, [statut, page])

  useEffect(() => {
    charger()
  }, [charger])

  async function annuler(d) {
    if (!window.confirm(`Annuler la demande « ${d.descriptionMarchandise} » ? Cette action est définitive.`)) return
    try {
      await api(`/transport-requests/${d.id}/cancel`, { method: 'POST' })
      setMessage(`Demande « ${d.descriptionMarchandise} » annulée.`)
      charger()
    } catch (e) {
      setErreur(e.message)
    }
  }

  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / TAILLE)) : 1

  return (
    <section>
      <div className="titre-page">
        <h1>Mes demandes</h1>
        <Link to="/chargeur/demandes/nouvelle" className="bouton">Nouvelle demande</Link>
      </div>
      <div className="onglets" role="tablist">
        {[['', 'Toutes'], ...Object.entries(LIBELLES_STATUT_DEMANDE)].map(([v, l]) => (
          <button key={v} type="button" role="tab" aria-selected={statut === v}
                  className={statut === v ? 'onglet onglet-actif' : 'onglet'} onClick={() => { setStatut(v); setPage(0) }}>
            {l}
          </button>
        ))}
      </div>
      {message && <Alerte type="succes">{message}</Alerte>}
      {erreur && <Alerte titre="Erreur">{erreur}</Alerte>}
      {!donnees && !erreur && <Chargement />}
      {donnees?.items.length === 0 && <Vide>Aucune demande{statut ? ' dans cette catégorie' : ''}.</Vide>}

      {donnees?.items.length > 0 && (
        <>
          <div className="tableau-conteneur">
            <table className="tableau">
              <thead><tr><th>Marchandise</th><th>Trajet</th><th>Chargement</th><th>Poids</th><th>Statut</th><th><span className="sr-only">Actions</span></th></tr></thead>
              <tbody>
                {donnees.items.map((d) => (
                  <Fragment key={d.id}>
                    <tr>
                      <td><strong>{d.descriptionMarchandise}</strong><div className="note">{d.categorie.libelle}</div></td>
                      <td>{d.villeDepart.libelle} → {d.villeArrivee.libelle}</td>
                      <td className="nowrap">{dateFr(d.dateChargement)}</td>
                      <td className="nowrap">{kg(d.poidsKg)}</td>
                      <td><BadgeDemande statut={d.statut} />{d.statut === 'PUBLIEE' && <div className="note">{d.nombreOffres} offre(s)</div>}</td>
                      <td>
                        <div className="actions-ligne">
                          <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => setOuverte(ouverte === d.id ? null : d.id)}>
                            {ouverte === d.id ? 'Masquer' : 'Détail'}
                          </button>
                          {d.modifiable && <Link to={`/chargeur/demandes/${d.id}/modifier`} className="bouton bouton-secondaire bouton-petit">Modifier</Link>}
                          {d.annulable && <button type="button" className="bouton bouton-danger bouton-petit" onClick={() => annuler(d)}>Annuler</button>}
                        </div>
                      </td>
                    </tr>
                    {ouverte === d.id && (
                      <tr className="ligne-detail">
                        <td colSpan={6}>
                          <dl className="liste-def">
                            <dt>Départ</dt><dd>{d.villeDepart.libelle}{d.adresseDepart && ` — ${d.adresseDepart}`}</dd>
                            <dt>Arrivée</dt><dd>{d.villeArrivee.libelle}{d.adresseArrivee && ` — ${d.adresseArrivee}`}</dd>
                            <dt>Livraison souhaitée</dt><dd>{dateFr(d.dateLivraisonSouhaitee)}</dd>
                            <dt>Volume</dt><dd>{d.volumeM3 ? `${d.volumeM3} m³` : '—'}</dd>
                            <dt>Camion exigé</dt><dd>{d.typeCamionRequis?.libelle ?? 'Tout type compatible'}</dd>
                            <dt>Contraintes</dt><dd>{d.contraintes || '—'}</dd>
                            <dt>Publiée le</dt><dd>{dateHeure(d.datePublication)}</dd>
                            {d.statut === 'PUBLIEE' && (<><dt>Expire le</dt><dd>{dateHeure(d.dateExpiration)} (sans offre acceptée)</dd></>)}
                            {d.dateAnnulation && (<><dt>Annulée le</dt><dd>{dateHeure(d.dateAnnulation)}</dd></>)}
                          </dl>
                          {d.missionId && <p><Link to={`/missions/${d.missionId}`} className="bouton bouton-secondaire bouton-petit">Suivre la mission #{d.missionId}</Link></p>}
                          <OffresDemande demande={d} onAcceptee={(texte) => { setMessage(texte); charger() }} />
                        </td>
                      </tr>
                    )}
                  </Fragment>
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
