import { useEffect, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { api } from '../api/client.js'
import { espaceDuRole, useAuth } from '../auth/AuthContext.jsx'
import { Alerte, Champ, Chargement } from '../components/ui.jsx'

const VIDE = {
  typeEntreprise: '',
  raisonSociale: '',
  numeroRC: '',
  telephone: '',
  emailEntreprise: '',
  adresse: '',
  villeId: '',
  nomComplet: '',
  email: '',
  motDePasse: '',
}

export default function Inscription() {
  const { utilisateur, connecter } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState(VIDE)
  const [confirmation, setConfirmation] = useState('')
  const [villes, setVilles] = useState(null)
  const [erreurVilles, setErreurVilles] = useState(null)
  const [envoi, setEnvoi] = useState(false)
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    api('/cities').then(setVilles).catch((e) => setErreurVilles(e.message))
  }, [])

  if (utilisateur) return <Navigate to={espaceDuRole(utilisateur.role)} replace />

  const maj = (champ) => (e) => setForm({ ...form, [champ]: e.target.value })
  const erreurChamp = (nom) => erreur?.champ?.(nom)
  const confirmationKo = confirmation.length > 0 && confirmation !== form.motDePasse

  async function soumettre(e) {
    e.preventDefault()
    if (confirmationKo) return
    setErreur(null)
    setEnvoi(true)
    try {
      await api('/auth/register', {
        method: 'POST',
        body: { ...form, villeId: form.villeId ? Number(form.villeId) : null },
      })
      const u = await connecter(form.email, form.motDePasse)
      navigate(espaceDuRole(u.role), { replace: true, state: { inscrit: true } })
    } catch (err) {
      setErreur(err)
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <section className="formulaire-page formulaire-large">
      <h1>Inscrire mon entreprise</h1>
      <p className="note">
        Votre entreprise sera <strong>en attente de validation</strong> par un administrateur. Vous pourrez publier des
        demandes ou des offres une fois validée.
      </p>
      {erreur && (
        <Alerte titre="Inscription impossible">
          {erreur.message}
          {erreur.details?.length > 0 && ' Corrigez les champs signalés ci-dessous.'}
        </Alerte>
      )}

      <form onSubmit={soumettre} className="formulaire" noValidate>
        <fieldset>
          <legend>Type d'entreprise</legend>
          <div className="choix-type">
            {[
              ['CHARGEUR', 'Chargeur', "J'ai des marchandises à transporter"],
              ['TRANSPORTEUR', 'Transporteur', "J'ai des camions"],
            ].map(([valeur, titre, aide]) => (
              <label key={valeur} className={`choix ${form.typeEntreprise === valeur ? 'choix-actif' : ''}`}>
                <input type="radio" name="type" value={valeur} checked={form.typeEntreprise === valeur}
                       onChange={maj('typeEntreprise')} />
                <strong>{titre}</strong>
                <span>{aide}</span>
              </label>
            ))}
          </div>
          {erreurChamp('typeEntreprise') && <span className="champ-message">{erreurChamp('typeEntreprise')}</span>}
        </fieldset>

        <fieldset>
          <legend>Entreprise</legend>
          <div className="grille-2">
            <Champ label="Raison sociale *" erreur={erreurChamp('raisonSociale')}>
              <input value={form.raisonSociale} onChange={maj('raisonSociale')} maxLength={200} />
            </Champ>
            <Champ label="Numéro RC *" erreur={erreurChamp('numeroRC')}>
              <input value={form.numeroRC} onChange={maj('numeroRC')} maxLength={50} />
            </Champ>
            <Champ label="Téléphone *" erreur={erreurChamp('telephone')}>
              <input type="tel" value={form.telephone} onChange={maj('telephone')} maxLength={30} placeholder="+212 6…" />
            </Champ>
            <Champ label="E-mail de l'entreprise" erreur={erreurChamp('emailEntreprise')}>
              <input type="email" value={form.emailEntreprise} onChange={maj('emailEntreprise')} maxLength={254} />
            </Champ>
            <Champ label="Ville *" erreur={erreurChamp('villeId') || erreurVilles}>
              {villes === null && !erreurVilles ? (
                <Chargement texte="Chargement des villes…" />
              ) : (
                <select value={form.villeId} onChange={maj('villeId')} disabled={!villes}>
                  <option value="">— Choisir —</option>
                  {(villes ?? []).map((v) => (
                    <option key={v.id} value={v.id}>{v.nom}</option>
                  ))}
                </select>
              )}
            </Champ>
            <Champ label="Adresse" erreur={erreurChamp('adresse')}>
              <input value={form.adresse} onChange={maj('adresse')} maxLength={300} />
            </Champ>
          </div>
        </fieldset>

        <fieldset>
          <legend>Votre compte</legend>
          <div className="grille-2">
            <Champ label="Nom complet *" erreur={erreurChamp('nomComplet')}>
              <input value={form.nomComplet} onChange={maj('nomComplet')} maxLength={150} autoComplete="name" />
            </Champ>
            <Champ label="E-mail (identifiant) *" erreur={erreurChamp('email')}>
              <input type="email" value={form.email} onChange={maj('email')} maxLength={254} autoComplete="username" />
            </Champ>
            <Champ label="Mot de passe *" erreur={erreurChamp('motDePasse')} aide="8 caractères minimum.">
              <input type="password" value={form.motDePasse} onChange={maj('motDePasse')} maxLength={128}
                     autoComplete="new-password" />
            </Champ>
            <Champ label="Confirmer le mot de passe *" erreur={confirmationKo ? 'Les mots de passe ne correspondent pas.' : null}>
              <input type="password" value={confirmation} onChange={(e) => setConfirmation(e.target.value)}
                     maxLength={128} autoComplete="new-password" />
            </Champ>
          </div>
        </fieldset>

        <button type="submit" className="bouton bouton-large" disabled={envoi || confirmationKo}>
          {envoi ? 'Inscription…' : "Envoyer l'inscription"}
        </button>
      </form>
      <p className="lien-bas">
        Déjà inscrit ? <Link to="/connexion">Se connecter</Link>
      </p>
    </section>
  )
}
