import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../../api/client.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import { Alerte, Champ, Chargement } from '../../components/ui.jsx'

const VIDE = {
  categorieId: '', descriptionMarchandise: '', poidsKg: '', volumeM3: '', typeCamionRequisId: '', contraintes: '',
  villeDepartId: '', adresseDepart: '', villeArriveeId: '', adresseArrivee: '', dateChargement: '', dateLivraisonSouhaitee: '',
}
const ETAPES = ['Marchandise', 'Trajet et dates', 'Vérification']
const CHAMPS_ETAPE = [
  ['categorieId', 'descriptionMarchandise', 'poidsKg', 'volumeM3', 'typeCamionRequisId', 'contraintes'],
  ['villeDepartId', 'adresseDepart', 'villeArriveeId', 'adresseArrivee', 'dateChargement', 'dateLivraisonSouhaitee'],
]
const dateFr = (iso) => (iso ? new Date(`${iso}T00:00:00`).toLocaleDateString('fr-FR') : '—')

/** Publication ou modification d'une demande, en 3 étapes (cahier, section 9 : formulaires découpés en étapes). */
export default function FormulaireDemande() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { utilisateur } = useAuth()
  const [form, setForm] = useState(VIDE)
  const [etape, setEtape] = useState(0)
  const [categories, setCategories] = useState(null)
  const [villes, setVilles] = useState([])
  const [chargement, setChargement] = useState(Boolean(id))
  const [erreur, setErreur] = useState(null)
  const [envoi, setEnvoi] = useState(false)
  const validee = utilisateur.entreprise?.statut === 'VALIDE'

  useEffect(() => {
    api('/cargo-categories').then(setCategories).catch((e) => setErreur(e))
    api('/cities').then(setVilles).catch(() => {})
    if (id) {
      api(`/transport-requests/${id}`)
        .then((d) => setForm({
          categorieId: d.categorie.id, descriptionMarchandise: d.descriptionMarchandise, poidsKg: d.poidsKg,
          volumeM3: d.volumeM3 ?? '', typeCamionRequisId: d.typeCamionRequis?.id ?? '', contraintes: d.contraintes ?? '',
          villeDepartId: d.villeDepart.id, adresseDepart: d.adresseDepart ?? '', villeArriveeId: d.villeArrivee.id,
          adresseArrivee: d.adresseArrivee ?? '', dateChargement: d.dateChargement, dateLivraisonSouhaitee: d.dateLivraisonSouhaitee,
        }))
        .catch((e) => setErreur(e))
        .finally(() => setChargement(false))
    }
  }, [id])

  const categorie = useMemo(() => categories?.find((c) => String(c.id) === String(form.categorieId)), [categories, form.categorieId])
  const nomVille = (v) => villes.find((x) => String(x.id) === String(v))?.nom ?? '—'
  const maj = (champ) => (e) => {
    const suite = { ...form, [champ]: e.target.value }
    if (champ === 'categorieId') suite.typeCamionRequisId = '' // les types compatibles dépendent de la catégorie
    if (champ === 'dateChargement' && (!form.dateLivraisonSouhaitee || form.dateLivraisonSouhaitee < e.target.value)) {
      suite.dateLivraisonSouhaitee = e.target.value
    }
    setForm(suite)
  }
  const err = (champ) => erreur?.champ?.(champ)

  async function envoyer() {
    setErreur(null)
    setEnvoi(true)
    const nb = (v) => (v === '' || v === null ? null : Number(v))
    const corps = {
      ...form,
      categorieId: nb(form.categorieId), poidsKg: nb(form.poidsKg), volumeM3: nb(form.volumeM3),
      typeCamionRequisId: nb(form.typeCamionRequisId), villeDepartId: nb(form.villeDepartId), villeArriveeId: nb(form.villeArriveeId),
      dateChargement: form.dateChargement || null, dateLivraisonSouhaitee: form.dateLivraisonSouhaitee || null,
    }
    try {
      const d = await api(id ? `/transport-requests/${id}` : '/transport-requests', { method: id ? 'PUT' : 'POST', body: corps })
      navigate('/chargeur/demandes', { state: { message: `Demande « ${d.descriptionMarchandise} » ${id ? 'modifiée' : 'publiée'}.` } })
    } catch (e) {
      setErreur(e)
      // Revenir à la première étape qui contient un champ en erreur.
      const champsEnErreur = (e.details ?? []).map((x) => x.champ)
      const premiere = CHAMPS_ETAPE.findIndex((liste) => liste.some((c) => champsEnErreur.includes(c)))
      if (premiere >= 0) setEtape(premiere)
    } finally {
      setEnvoi(false)
    }
  }

  if (chargement) return <Chargement />

  return (
    <section className="formulaire-page formulaire-large">
      <h1>{id ? 'Modifier la demande' : 'Nouvelle demande de transport'}</h1>
      {!validee && (
        <Alerte type="attention" titre="Entreprise non validée">
          Votre entreprise doit être validée par l'administrateur avant de publier une demande.
        </Alerte>
      )}
      <ol className="etapes" aria-label="Étapes">
        {ETAPES.map((libelle, i) => (
          <li key={libelle} className={i === etape ? 'etape-active' : i < etape ? 'etape-faite' : ''}>{i + 1}. {libelle}</li>
        ))}
      </ol>
      {erreur && <Alerte titre="Impossible d'enregistrer">{erreur.message}{erreur.details?.length > 0 && ' Corrigez les champs signalés.'}</Alerte>}

      <div className="formulaire">
        {etape === 0 && (
          <div className="grille-2">
            <Champ label="Catégorie de marchandise *" erreur={err('categorieId')}>
              <select value={form.categorieId} onChange={maj('categorieId')} disabled={!categories}>
                <option value="">— Choisir —</option>
                {(categories ?? []).map((c) => <option key={c.id} value={c.id}>{c.libelle}</option>)}
              </select>
            </Champ>
            <Champ label="Description de la marchandise *" erreur={err('descriptionMarchandise')}>
              <input value={form.descriptionMarchandise} maxLength={300} onChange={maj('descriptionMarchandise')} placeholder="ex. Tomates fraîches en cagettes" />
            </Champ>
            <Champ label="Poids (kg) *" erreur={err('poidsKg')}>
              <input type="number" min="0" step="0.01" value={form.poidsKg} onChange={maj('poidsKg')} />
            </Champ>
            <Champ label="Volume (m³)" erreur={err('volumeM3')} aide="Facultatif">
              <input type="number" min="0" step="0.01" value={form.volumeM3} onChange={maj('volumeM3')} />
            </Champ>
            <Champ label="Type de camion exigé" erreur={err('typeCamionRequisId')} aide="Facultatif : parmi les types compatibles avec la catégorie">
              <select value={form.typeCamionRequisId} onChange={maj('typeCamionRequisId')} disabled={!categorie}>
                <option value="">Tout type compatible</option>
                {(categorie?.typesCamion ?? []).map((t) => <option key={t.id} value={t.id}>{t.libelle}</option>)}
              </select>
            </Champ>
            <Champ label="Contraintes particulières" erreur={err('contraintes')}>
              <input value={form.contraintes} maxLength={1000} onChange={maj('contraintes')} placeholder="ex. température contrôlée, fragile" />
            </Champ>
            {categorie?.contraintes && <p className="note">Contraintes de la catégorie : {categorie.contraintes}</p>}
          </div>
        )}

        {etape === 1 && (
          <div className="grille-2">
            <Champ label="Ville de départ *" erreur={err('villeDepartId')}>
              <select value={form.villeDepartId} onChange={maj('villeDepartId')}>
                <option value="">— Choisir —</option>
                {villes.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
              </select>
            </Champ>
            <Champ label="Adresse de chargement" erreur={err('adresseDepart')}>
              <input value={form.adresseDepart} maxLength={300} onChange={maj('adresseDepart')} />
            </Champ>
            <Champ label="Ville d'arrivée *" erreur={err('villeArriveeId')}>
              <select value={form.villeArriveeId} onChange={maj('villeArriveeId')}>
                <option value="">— Choisir —</option>
                {villes.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
              </select>
            </Champ>
            <Champ label="Adresse de livraison" erreur={err('adresseArrivee')}>
              <input value={form.adresseArrivee} maxLength={300} onChange={maj('adresseArrivee')} />
            </Champ>
            <Champ label="Date de chargement *" erreur={err('dateChargement')} aide="Sans offre acceptée, la demande expire à la fin de ce jour.">
              <input type="date" value={form.dateChargement} onChange={maj('dateChargement')} />
            </Champ>
            <Champ label="Livraison souhaitée le *" erreur={err('dateLivraisonSouhaitee')}>
              <input type="date" value={form.dateLivraisonSouhaitee} min={form.dateChargement || undefined} onChange={maj('dateLivraisonSouhaitee')} />
            </Champ>
          </div>
        )}

        {etape === 2 && (
          <dl className="liste-def">
            <dt>Catégorie</dt><dd>{categorie?.libelle ?? '—'}</dd>
            <dt>Marchandise</dt><dd>{form.descriptionMarchandise || '—'}</dd>
            <dt>Poids</dt><dd>{form.poidsKg ? `${Number(form.poidsKg).toLocaleString('fr-FR')} kg` : '—'}{form.volumeM3 && ` · ${form.volumeM3} m³`}</dd>
            <dt>Camion</dt><dd>{categorie?.typesCamion.find((t) => String(t.id) === String(form.typeCamionRequisId))?.libelle ?? 'Tout type compatible'}</dd>
            <dt>Contraintes</dt><dd>{form.contraintes || '—'}</dd>
            <dt>Trajet</dt><dd>{nomVille(form.villeDepartId)} → {nomVille(form.villeArriveeId)}</dd>
            <dt>Chargement</dt><dd>{dateFr(form.dateChargement)}</dd>
            <dt>Livraison souhaitée</dt><dd>{dateFr(form.dateLivraisonSouhaitee)}</dd>
          </dl>
        )}

        <div className="actions">
          {etape > 0 && <button type="button" className="bouton bouton-secondaire" onClick={() => setEtape(etape - 1)}>Précédent</button>}
          {etape < 2 && <button type="button" className="bouton" onClick={() => setEtape(etape + 1)}>Suivant</button>}
          {etape === 2 && (
            <button type="button" className="bouton" onClick={envoyer} disabled={envoi || !validee}>
              {envoi ? 'Envoi…' : id ? 'Enregistrer les modifications' : 'Publier la demande'}
            </button>
          )}
          <Link to="/chargeur/demandes" className="bouton bouton-secondaire">Annuler</Link>
        </div>
      </div>
    </section>
  )
}
