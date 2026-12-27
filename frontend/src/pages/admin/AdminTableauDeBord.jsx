import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api/client.js'
import { LIBELLES_STATUT_DEMANDE } from '../../components/demandes.jsx'
import { LIBELLES_STATUT_MISSION } from '../../components/missions.jsx'
import { LIBELLES_STATUT_OFFRE } from '../../components/offres.jsx'
import { Alerte, Chargement } from '../../components/ui.jsx'

const STATUTS_VALIDATION = { EN_ATTENTE: 'En attente', VALIDE: 'Validées', REFUSE: 'Refusées' }
const nb = (v) => Number(v ?? 0).toLocaleString('fr-FR')

function Tuile({ libelle, valeur, detail, lien }) {
  const contenu = (
    <>
      <span className="tuile-libelle">{libelle}</span>
      <span className="tuile-valeur">{valeur}</span>
      {detail && <span className="tuile-detail">{detail}</span>}
    </>
  )
  return lien ? <Link to={lien} className="tuile tuile-lien">{contenu}</Link> : <div className="tuile">{contenu}</div>
}

/** Répartition par statut sous forme de tableau (lisible, accessible, sans dépendre de la couleur). */
function Repartition({ titre, donnees, libelles }) {
  const total = Object.values(donnees).reduce((s, v) => s + v, 0)
  return (
    <article className="carte">
      <h2>{titre}</h2>
      <table className="tableau tableau-compact">
        <thead><tr><th>Statut</th><th className="num">Nombre</th><th className="num">Part</th></tr></thead>
        <tbody>
          {Object.entries(libelles).map(([cle, libelle]) => (
            <tr key={cle}>
              <td>{libelle}</td>
              <td className="num">{nb(donnees[cle])}</td>
              <td className="num">{total ? `${Math.round(((donnees[cle] ?? 0) * 100) / total)} %` : '—'}</td>
            </tr>
          ))}
        </tbody>
        <tfoot><tr><th>Total</th><th className="num">{nb(total)}</th><th /></tr></tfoot>
      </table>
    </article>
  )
}

/** Tableau de bord statistique de l'administrateur (cahier 3.4). */
export default function AdminTableauDeBord() {
  const [t, setT] = useState(null)
  const [erreur, setErreur] = useState(null)
  useEffect(() => {
    api('/admin/pilotage/dashboard').then(setT).catch((e) => setErreur(e.message))
  }, [])
  if (erreur) return <Alerte titre="Chargement impossible">{erreur}</Alerte>
  if (!t) return <Chargement />
  return (
    <section>
      <div className="titre-page"><h1>Tableau de bord</h1></div>
      <div className="tuiles">
        <Tuile libelle="Entreprises à valider" valeur={nb(t.entreprisesParStatut.EN_ATTENTE)} lien="/admin/entreprises" />
        <Tuile libelle="Documents à vérifier" valeur={nb(t.documentsEnAttente)} detail={`${nb(t.chauffeursEnAttente)} chauffeur(s) à vérifier`} lien="/admin/entreprises" />
        <Tuile libelle="Demandes" valeur={nb(t.totalDemandes)} detail={`${nb(t.demandesParStatut.PUBLIEE)} ouvertes aux offres`} lien="/admin/demandes" />
        <Tuile libelle="Taux d'attribution" valeur={t.tauxAttribution == null ? '—' : `${t.tauxAttribution.toLocaleString('fr-FR')} %`}
               detail="demandes attribuées ou clôturées, hors annulées" />
        <Tuile libelle="Missions en cours" valeur={nb(['ATTRIBUEE', 'CHARGEE', 'EN_TRANSIT'].reduce((s, k) => s + (t.missionsParStatut[k] ?? 0), 0))} lien="/admin/supervision" />
        <Tuile libelle="Note moyenne des transporteurs" valeur={t.noteMoyenne == null ? '—' : `${t.noteMoyenne.toLocaleString('fr-FR')} / 5`} detail={`${nb(t.evaluations)} évaluation(s)`} />
        <Tuile libelle="Incidents déclarés" valeur={nb(t.incidents)} lien="/admin/supervision?onglet=incidents" />
        <Tuile libelle="Utilisateurs actifs" valeur={nb(t.utilisateursActifs)} detail={`${nb(t.camions)} camion(s) enregistré(s)`} lien="/admin/utilisateurs" />
      </div>
      <div className="cartes-2">
        <Repartition titre="Demandes par statut" donnees={t.demandesParStatut} libelles={LIBELLES_STATUT_DEMANDE} />
        <Repartition titre="Missions par statut" donnees={t.missionsParStatut} libelles={LIBELLES_STATUT_MISSION} />
        <Repartition titre="Offres par statut" donnees={t.offresParStatut} libelles={LIBELLES_STATUT_OFFRE} />
        <Repartition titre="Entreprises par statut" donnees={t.entreprisesParStatut} libelles={STATUTS_VALIDATION} />
      </div>
      <p className="note">{nb(t.notifications)} notification(s) traitée(s) — voir l'onglet « Notifications » de la supervision.</p>
    </section>
  )
}
