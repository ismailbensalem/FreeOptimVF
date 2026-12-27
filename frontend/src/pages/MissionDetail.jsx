import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api/client.js'
import { useAuth } from '../auth/AuthContext.jsx'
import CarteMission from '../components/CarteMission.jsx'
import { dateFr, kg } from '../components/demandes.jsx'
import { BadgeMission, Frise, LIBELLES_STATUT_MISSION } from '../components/missions.jsx'
import { mad } from '../components/offres.jsx'
import { Alerte, Champ, Chargement, dateHeure } from '../components/ui.jsx'

/** Suivi d'une mission : statuts et historique, chauffeur, carte (position simulée), incidents, évaluation. */
export default function MissionDetail() {
  const { id } = useParams()
  const { utilisateur } = useAuth()
  const [mission, setMission] = useState(null)
  const [historique, setHistorique] = useState([])
  const [incidents, setIncidents] = useState([])
  const [erreur, setErreur] = useState(null)
  const [message, setMessage] = useState(null)

  const charger = useCallback(async () => {
    try {
      const [m, h, i] = await Promise.all([api(`/missions/${id}`), api(`/missions/${id}/history`), api(`/missions/${id}/incidents`)])
      setMission(m)
      setHistorique(h)
      setIncidents(i)
    } catch (e) {
      setErreur(e)
    }
  }, [id])

  useEffect(() => {
    charger()
  }, [charger])

  const apres = (texte) => { setMessage(texte); setErreur(null); charger() }

  if (erreur && !mission) return <Alerte titre={erreur.status === 404 ? 'Mission introuvable' : 'Erreur'}>{erreur.message}</Alerte>
  if (!mission) return <Chargement />

  const retour = utilisateur.role === 'ADMIN' ? '/admin/supervision' : utilisateur.role === 'CHARGEUR' ? '/chargeur/missions' : '/transporteur/missions'
  const action = (code) => mission.actions.includes(code)
  const suivant = mission.actions.find((a) => a.startsWith('STATUT_'))?.slice(7)

  return (
    <section>
      <p><Link to={retour}>← Retour</Link></p>
      <div className="titre-page">
        <h1>Mission #{mission.id} — {mission.marchandise}</h1>
        <BadgeMission statut={mission.statut} />
      </div>
      {message && <Alerte type="succes">{message}</Alerte>}
      {erreur && <Alerte>{erreur.message}</Alerte>}
      <Frise statut={mission.statut} />

      <div className="cartes-2">
        <article className="carte">
          <h2>Transport</h2>
          <dl className="liste-def">
            <dt>Trajet</dt><dd>{mission.villeDepart.nom} → {mission.villeArrivee.nom}</dd>
            {mission.adresseDepart && (<><dt>Chargement</dt><dd>{mission.adresseDepart}</dd></>)}
            {mission.adresseArrivee && (<><dt>Livraison</dt><dd>{mission.adresseArrivee}</dd></>)}
            <dt>Période réservée</dt><dd>{dateFr(mission.dateDebut)} – {dateFr(mission.dateFin)}</dd>
            <dt>Marchandise</dt><dd>{mission.categorie} · {kg(mission.poidsKg)}</dd>
            <dt>Prix convenu</dt><dd>{mad(mission.prix)}</dd>
          </dl>
        </article>
        <article className="carte">
          <h2>Intervenants</h2>
          <dl className="liste-def">
            <dt>Chargeur</dt><dd>{mission.chargeur.libelle}</dd>
            <dt>Transporteur</dt><dd>{mission.transporteur.libelle}</dd>
            <dt>Camion</dt><dd>{mission.camion.libelle} ({mission.typeCamion})</dd>
            <dt>Chauffeur</dt><dd>{mission.chauffeur?.libelle ?? <span className="note">Non affecté</span>}</dd>
          </dl>
          {action('AFFECTER_CHAUFFEUR') && <AffecterChauffeur mission={mission} onFait={apres} onErreur={setErreur} />}
        </article>
      </div>

      {(suivant || action('ANNULER')) && (
        <article className="carte espace-haut">
          <h2>Action</h2>
          {suivant && <ChangerStatut mission={mission} suivant={suivant} onFait={apres} onErreur={setErreur} />}
          {action('ANNULER') && <Annuler mission={mission} onFait={apres} onErreur={setErreur} />}
        </article>
      )}

      {action('EVALUER') && <Evaluer mission={mission} onFait={apres} onErreur={setErreur} />}
      {mission.evaluation && (
        <article className="carte espace-haut">
          <h2>Évaluation du transporteur</h2>
          <p><span className="etoiles">{'★'.repeat(mission.evaluation.note)}{'☆'.repeat(5 - mission.evaluation.note)}</span> {mission.evaluation.note}/5</p>
          {mission.evaluation.commentaire && <p>« {mission.evaluation.commentaire} »</p>}
        </article>
      )}

      <article className="carte espace-haut">
        <h2>Suivi sur la carte</h2>
        <CarteMission mission={mission} />
      </article>

      <div className="cartes-2">
        <article className="carte">
          <h2>Historique des statuts</h2>
          <ol className="historique">
            {historique.map((h, i) => (
              <li key={i}>
                <strong>{LIBELLES_STATUT_MISSION[h.statutApres]}</strong> — {dateHeure(h.dateHeure)}
                <div className="note">par {h.auteur}{h.commentaire && ` · « ${h.commentaire} »`}</div>
              </li>
            ))}
          </ol>
        </article>
        <article className="carte">
          <h2>Incidents ({incidents.length})</h2>
          {incidents.length === 0 && <p className="note">Aucun incident déclaré.</p>}
          <ul className="liste-simple">
            {incidents.map((i) => (
              <li key={i.id}><strong>{dateHeure(i.dateHeureIncident)}</strong> — {i.description}<div className="note">Déclaré par {i.auteur}</div></li>
            ))}
          </ul>
          {action('DECLARER_INCIDENT') && <DeclarerIncident mission={mission} onFait={apres} onErreur={setErreur} />}
          <p className="note">La plateforme enregistre les incidents sans désigner de responsable.</p>
        </article>
      </div>
    </section>
  )
}

function ChangerStatut({ mission, suivant, onFait, onErreur }) {
  const [commentaire, setCommentaire] = useState('')
  const [envoi, setEnvoi] = useState(false)
  async function valider() {
    setEnvoi(true)
    try {
      await api(`/missions/${mission.id}/status`, { method: 'POST', body: { statut: suivant, commentaire } })
      onFait(`Mission passée au statut « ${LIBELLES_STATUT_MISSION[suivant]} ».`)
      setCommentaire('')
    } catch (e) {
      onErreur(e)
    } finally {
      setEnvoi(false)
    }
  }
  return (
    <div className="ligne-action">
      <Champ label="Commentaire (facultatif)"><input value={commentaire} maxLength={1000} onChange={(e) => setCommentaire(e.target.value)} /></Champ>
      <button type="button" className="bouton" onClick={valider} disabled={envoi}>
        {suivant === 'CLOTUREE' ? 'Confirmer la réception et clôturer' : `Déclarer : ${LIBELLES_STATUT_MISSION[suivant].toLowerCase()}`}
      </button>
    </div>
  )
}

function AffecterChauffeur({ mission, onFait, onErreur }) {
  const [chauffeurs, setChauffeurs] = useState([])
  const [choix, setChoix] = useState(mission.chauffeur?.id ?? '')
  useEffect(() => {
    api('/drivers').then((l) => setChauffeurs(l.filter((c) => c.statut === 'VALIDE' && !c.permisExpire))).catch(() => {})
  }, [])
  async function affecter() {
    try {
      await api(`/missions/${mission.id}/driver`, { method: 'PUT', body: { chauffeurId: Number(choix) } })
      onFait('Chauffeur affecté.')
    } catch (e) {
      onErreur(e)
    }
  }
  return (
    <div className="ligne-action">
      <Champ label="Chauffeur (vérifié par l'admin)">
        <select value={choix} onChange={(e) => setChoix(e.target.value)}>
          <option value="">— Choisir —</option>
          {chauffeurs.map((c) => <option key={c.id} value={c.id}>{c.prenom} {c.nom} — permis {c.categoriePermis}</option>)}
        </select>
      </Champ>
      <button type="button" className="bouton bouton-secondaire" onClick={affecter} disabled={!choix}>Affecter</button>
      {chauffeurs.length === 0 && <p className="note">Aucun chauffeur vérifié disponible (menu « Chauffeurs »).</p>}
    </div>
  )
}

function Annuler({ mission, onFait, onErreur }) {
  async function annuler() {
    if (!window.confirm('Annuler cette mission ? La demande sera annulée et le camion libéré. Cette action est définitive.')) return
    try {
      await api(`/transport-requests/${mission.demandeId}/cancel`, { method: 'POST' })
      onFait('Mission annulée : le camion est libéré.')
    } catch (e) {
      onErreur(e)
    }
  }
  return <button type="button" className="bouton bouton-danger" onClick={annuler}>Annuler la mission (avant chargement)</button>
}

function Evaluer({ mission, onFait, onErreur }) {
  const [note, setNote] = useState(0)
  const [commentaire, setCommentaire] = useState('')
  async function envoyer() {
    try {
      await api(`/missions/${mission.id}/review`, { method: 'POST', body: { note, commentaire } })
      onFait('Merci : votre évaluation est enregistrée.')
    } catch (e) {
      onErreur(e)
    }
  }
  return (
    <article className="carte espace-haut">
      <h2>Évaluer le transporteur</h2>
      <p className="note">Une seule évaluation par mission, de 1 à 5.</p>
      <div className="etoiles-choix" role="radiogroup" aria-label="Note">
        {[1, 2, 3, 4, 5].map((n) => (
          <button key={n} type="button" role="radio" aria-checked={note === n} aria-label={`${n} sur 5`}
                  className={n <= note ? 'etoile active' : 'etoile'} onClick={() => setNote(n)}>★</button>
        ))}
      </div>
      <Champ label="Commentaire"><textarea rows={2} maxLength={1000} value={commentaire} onChange={(e) => setCommentaire(e.target.value)} /></Champ>
      <div className="actions"><button type="button" className="bouton" disabled={note === 0} onClick={envoyer}>Envoyer l'évaluation</button></div>
    </article>
  )
}

function DeclarerIncident({ mission, onFait, onErreur }) {
  const [ouvert, setOuvert] = useState(false)
  const [description, setDescription] = useState('')
  const [quand, setQuand] = useState(() => new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 16))
  async function declarer() {
    try {
      await api(`/missions/${mission.id}/incidents`, { method: 'POST', body: { description, dateHeureIncident: new Date(quand).toISOString() } })
      setOuvert(false)
      setDescription('')
      onFait('Incident enregistré.')
    } catch (e) {
      onErreur(e)
    }
  }
  if (!ouvert) return <button type="button" className="bouton bouton-secondaire bouton-petit" onClick={() => setOuvert(true)}>Déclarer un incident</button>
  return (
    <div className="encart">
      <Champ label="Description *"><textarea rows={3} maxLength={2000} value={description} onChange={(e) => setDescription(e.target.value)} /></Champ>
      <Champ label="Date et heure de l'incident *"><input type="datetime-local" value={quand} onChange={(e) => setQuand(e.target.value)} /></Champ>
      <div className="actions">
        <button type="button" className="bouton" onClick={declarer} disabled={!description.trim()}>Enregistrer l'incident</button>
        <button type="button" className="bouton bouton-secondaire" onClick={() => setOuvert(false)}>Annuler</button>
      </div>
    </div>
  )
}
