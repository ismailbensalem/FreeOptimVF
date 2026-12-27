import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api/client.js'
import { dateFr, kg } from '../../components/demandes.jsx'
import { EvaluationCamion } from '../../components/matching.jsx'
import FormulaireOffre from '../../components/FormulaireOffre.jsx'
import { Alerte, Champ, Chargement, Vide } from '../../components/ui.jsx'

const FILTRES_VIDES = { villeDepartId: '', dateChargement: '', typeCamionId: '', poidsMaxKg: '' }

/** Demandes publiées compatibles avec les camions du transporteur (matching par règles, sans IA). */
export default function DemandesCompatibles() {
  const [filtres, setFiltres] = useState(FILTRES_VIDES)
  const [liste, setListe] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [villes, setVilles] = useState([])
  const [types, setTypes] = useState([])
  const [ouverte, setOuverte] = useState(null)   // id de la demande dont le détail est affiché
  const [detail, setDetail] = useState(null)     // résultat complet du matching (tous mes camions)
  const [message, setMessage] = useState(null)

  const charger = useCallback(() => {
    setErreur(null)
    setListe(null)
    const q = Object.entries(filtres).filter(([, v]) => v !== '').map(([k, v]) => `${k}=${encodeURIComponent(v)}`).join('&')
    api(`/transport-requests/compatible${q ? `?${q}` : ''}`).then(setListe).catch((e) => setErreur(e.message))
  }, [filtres])

  useEffect(() => {
    charger()
    api('/cities').then(setVilles).catch(() => {})
    api('/truck-types').then(setTypes).catch(() => {})
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  async function ouvrir(id) {
    if (ouverte === id) { setOuverte(null); return }
    setOuverte(id)
    setDetail(null)
    try {
      setDetail(await api(`/matching/requests/${id}`))
    } catch (e) {
      setDetail({ erreur: e.message })
    }
  }

  const maj = (champ) => (e) => setFiltres({ ...filtres, [champ]: e.target.value })

  return (
    <section>
      <div className="titre-page"><h1>Demandes compatibles</h1></div>
      <p className="note">Les demandes sont rapprochées de vos camions par des règles explicites : type, capacité, ville, dates, camion libre, statut administratif.</p>
      {message && <Alerte type="succes">{message}</Alerte>}

      <form className="formulaire formulaire-ligne" onSubmit={(e) => { e.preventDefault(); charger() }}>
        <div className="grille-3">
          <Champ label="Ville de départ">
            <select value={filtres.villeDepartId} onChange={maj('villeDepartId')}>
              <option value="">Toutes</option>
              {villes.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
            </select>
          </Champ>
          <Champ label="Date de chargement"><input type="date" value={filtres.dateChargement} onChange={maj('dateChargement')} /></Champ>
          <Champ label="Type de camion">
            <select value={filtres.typeCamionId} onChange={maj('typeCamionId')}>
              <option value="">Tous</option>
              {types.map((t) => <option key={t.id} value={t.id}>{t.libelle}</option>)}
            </select>
          </Champ>
          <Champ label="Poids maximal (kg)"><input type="number" min="0" value={filtres.poidsMaxKg} onChange={maj('poidsMaxKg')} /></Champ>
        </div>
        <div className="actions">
          <button type="submit" className="bouton">Filtrer</button>
          <button type="button" className="bouton bouton-secondaire" onClick={() => setFiltres(FILTRES_VIDES)}>Effacer les filtres</button>
        </div>
      </form>

      {erreur && <Alerte titre="Chargement impossible">{erreur}</Alerte>}
      {!liste && !erreur && <Chargement />}
      {liste?.length === 0 && (
        <Vide>Aucune demande compatible pour le moment. Vérifiez que vos camions sont actifs et que vos disponibilités couvrent les dates et villes recherchées.</Vide>
      )}
      {liste?.map(({ demande: d, camionsCompatibles }) => (
        <article key={d.id} className="carte carte-demande">
          <div className="titre-page">
            <div>
              <h2>{d.descriptionMarchandise} — {kg(d.poidsKg)}</h2>
              <p className="note">{d.categorie.libelle} · {d.villeDepart.libelle} → {d.villeArrivee.libelle} · chargement le {dateFr(d.dateChargement)}, livraison souhaitée le {dateFr(d.dateLivraisonSouhaitee)}</p>
              {d.contraintes && <p className="note">Contraintes : {d.contraintes}</p>}
            </div>
            <div className="actions-ligne">
              <span className="badge badge-valide">{camionsCompatibles.length} camion(s) compatible(s)</span>
              <button type="button" className="bouton bouton-petit" onClick={() => ouvrir(d.id)}>
                {ouverte === d.id ? 'Masquer' : 'Voir le détail et proposer un prix'}
              </button>
            </div>
          </div>
          {ouverte === d.id && (
            <div className="espace-haut">
              {!detail && <Chargement />}
              {detail?.erreur && <Alerte>{detail.erreur}</Alerte>}
              {detail?.evaluations && (
                <>
                  <FormulaireOffre demande={d} camions={detail.evaluations.filter((e) => e.compatible)}
                                   onEnvoyee={(texte) => { setMessage(texte); setOuverte(null); charger() }} />
                  <h3>Évaluation de chacun de vos camions</h3>
                  {detail.evaluations.map((e) => <EvaluationCamion key={e.camionId} evaluation={e} />)}
                </>
              )}
            </div>
          )}
        </article>
      ))}
    </section>
  )
}
