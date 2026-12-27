import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api } from '../../api/client.js'
import { dateFr } from '../../components/demandes.jsx'
import { BadgeMission } from '../../components/missions.jsx'
import { BadgeOffre, mad } from '../../components/offres.jsx'
import { Alerte, Chargement, dateHeure, Vide } from '../../components/ui.jsx'

const ONGLETS = [['missions', 'Missions'], ['offres', 'Offres'], ['incidents', 'Incidents'], ['evaluations', 'Évaluations'], ['notifications', 'Notifications']]
const CHEMINS = { missions: 'missions', offres: 'offers', incidents: 'incidents', evaluations: 'reviews', notifications: 'notifications' }

/** Supervision : missions, offres, incidents, évaluations, notifications (cahier 3.4). */
export default function AdminSupervision() {
  const [params, setParams] = useSearchParams()
  const onglet = CHEMINS[params.get('onglet')] ? params.get('onglet') : 'missions'
  const [page, setPage] = useState(0)
  const [donnees, setDonnees] = useState(null)
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    setDonnees(null)
    setErreur(null)
    api(`/admin/supervision/${CHEMINS[onglet]}?page=${page}&size=20`).then(setDonnees).catch((e) => setErreur(e.message))
  }, [onglet, page])

  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / 20)) : 1
  return (
    <section>
      <div className="titre-page"><h1>Supervision</h1></div>
      <div className="onglets" role="tablist">
        {ONGLETS.map(([cle, libelle]) => (
          <button key={cle} type="button" role="tab" aria-selected={onglet === cle} className={onglet === cle ? 'onglet onglet-actif' : 'onglet'}
                  onClick={() => { setParams({ onglet: cle }); setPage(0) }}>{libelle}</button>
        ))}
      </div>
      {onglet === 'notifications' && (
        <p className="note">En mode local (FRETOPTIM_MAIL_MODE=log), aucun e-mail n'est réellement envoyé : chaque notification est enregistrée ici avec le statut « JOURNALISEE ».</p>
      )}
      {erreur && <Alerte>{erreur}</Alerte>}
      {!donnees && !erreur && <Chargement />}
      {donnees?.items.length === 0 && <Vide>Rien à afficher.</Vide>}
      {donnees?.items.length > 0 && (
        <>
          <div className="tableau-conteneur">
            <table className="tableau">
              {onglet === 'missions' && (<>
                <thead><tr><th>N°</th><th>Marchandise</th><th>Trajet</th><th>Dates</th><th>Chargeur → transporteur</th><th>Statut</th></tr></thead>
                <tbody>{donnees.items.map((m) => (
                  <tr key={m.id}><td><Link to={`/missions/${m.id}`}>#{m.id}</Link></td><td>{m.marchandise}</td><td>{m.villeDepart.nom} → {m.villeArrivee.nom}</td>
                    <td className="nowrap">{dateFr(m.dateDebut)} – {dateFr(m.dateFin)}</td><td>{m.chargeur.libelle} → {m.transporteur.libelle}</td><td><BadgeMission statut={m.statut} /></td></tr>
                ))}</tbody>
              </>)}
              {onglet === 'offres' && (<>
                <thead><tr><th>Demande</th><th>Transporteur</th><th>Camion</th><th>Prix</th><th>Date</th><th>Statut</th></tr></thead>
                <tbody>{donnees.items.map((o) => (
                  <tr key={o.id}><td>{o.demandeResume}</td><td>{o.transporteur.libelle}</td><td>{o.immatriculation}</td><td className="nowrap">{mad(o.prix)}</td>
                    <td className="nowrap">{dateHeure(o.dateProposition)}</td><td><BadgeOffre statut={o.statut} /></td></tr>
                ))}</tbody>
              </>)}
              {onglet === 'incidents' && (<>
                <thead><tr><th>Mission</th><th>Date de l'incident</th><th>Description</th><th>Déclaré par</th></tr></thead>
                <tbody>{donnees.items.map((i) => (
                  <tr key={i.id}><td><Link to={`/missions/${i.missionId}`}>#{i.missionId}</Link></td><td className="nowrap">{dateHeure(i.dateHeureIncident)}</td><td>{i.description}</td><td>{i.auteur}</td></tr>
                ))}</tbody>
              </>)}
              {onglet === 'evaluations' && (<>
                <thead><tr><th>Mission</th><th>Transporteur</th><th>Chargeur</th><th>Note</th><th>Commentaire</th></tr></thead>
                <tbody>{donnees.items.map((e) => (
                  <tr key={e.id}><td><Link to={`/missions/${e.missionId}`}>#{e.missionId}</Link></td><td>{e.transporteur}</td><td>{e.chargeur}</td>
                    <td className="nowrap"><span className="etoiles">{'★'.repeat(e.note)}{'☆'.repeat(5 - e.note)}</span></td><td>{e.commentaire || '—'}</td></tr>
                ))}</tbody>
              </>)}
              {onglet === 'notifications' && (<>
                <thead><tr><th>Date</th><th>Destinataire</th><th>Sujet</th><th>Statut</th></tr></thead>
                <tbody>{donnees.items.map((n) => (
                  <tr key={n.id}><td className="nowrap">{dateHeure(n.dateCreation)}</td><td>{n.destinataire}</td><td>{n.sujet}<div className="note">{n.corps}</div></td>
                    <td><code>{n.statut}</code>{n.erreur && <div className="note">{n.erreur}</div>}</td></tr>
                ))}</tbody>
              </>)}
            </table>
          </div>
          <div className="pagination">
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</button>
            <span>Page {page + 1} / {pages} — {donnees.total} élément(s)</span>
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Suivant</button>
          </div>
        </>
      )}
    </section>
  )
}
