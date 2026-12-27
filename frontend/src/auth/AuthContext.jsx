import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api, definirJeton, definirSurSessionExpiree } from '../api/client.js'

// Session conservée le temps de l'onglet (sessionStorage) ; le serveur reste seul juge des droits.
const CLE = 'fretoptim.session'
const AuthContext = createContext(null)

function lireSession() {
  try {
    return JSON.parse(sessionStorage.getItem(CLE)) || null
  } catch {
    return null
  }
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(lireSession) // { token, utilisateur }
  const [verification, setVerification] = useState(Boolean(lireSession()))
  const [messageSession, setMessageSession] = useState(null)

  const enregistrer = useCallback((nouvelle) => {
    definirJeton(nouvelle?.token ?? null)
    if (nouvelle) sessionStorage.setItem(CLE, JSON.stringify(nouvelle))
    else sessionStorage.removeItem(CLE)
    setSession(nouvelle)
  }, [])

  // Jeton expiré ou révoqué : retour à la connexion avec un message.
  useEffect(() => {
    definirSurSessionExpiree(() => {
      enregistrer(null)
      setMessageSession('Votre session a expiré. Veuillez vous reconnecter.')
    })
  }, [enregistrer])

  // Au chargement : on revérifie la session auprès du serveur (GET /auth/me).
  useEffect(() => {
    const initiale = lireSession()
    if (!initiale) return
    definirJeton(initiale.token)
    api('/auth/me')
      .then((utilisateur) => enregistrer({ token: initiale.token, utilisateur }))
      .catch(() => enregistrer(null))
      .finally(() => setVerification(false))
  }, [enregistrer])

  const connecter = useCallback(
    async (email, motDePasse) => {
      const reponse = await api('/auth/login', { method: 'POST', body: { email, motDePasse } })
      setMessageSession(null)
      enregistrer({ token: reponse.token, utilisateur: reponse.utilisateur })
      return reponse.utilisateur
    },
    [enregistrer],
  )

  const deconnecter = useCallback(async () => {
    try {
      await api('/auth/logout', { method: 'POST' })
    } catch {
      // Même si le serveur ne répond pas, la session locale est supprimée.
    }
    setMessageSession('Vous êtes déconnecté.')
    enregistrer(null)
  }, [enregistrer])

  /** Relit le profil (ex. après une validation par l'admin). */
  const rafraichir = useCallback(async () => {
    const utilisateur = await api('/auth/me')
    enregistrer({ token: session.token, utilisateur })
    return utilisateur
  }, [enregistrer, session])

  const valeur = useMemo(
    () => ({
      utilisateur: session?.utilisateur ?? null,
      verification,
      messageSession,
      connecter,
      deconnecter,
      rafraichir,
    }),
    [session, verification, messageSession, connecter, deconnecter, rafraichir],
  )

  return <AuthContext.Provider value={valeur}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}

/** Page d'accueil de chaque rôle après connexion. */
export function espaceDuRole(role) {
  return { ADMIN: '/admin', CHARGEUR: '/chargeur', TRANSPORTEUR: '/transporteur' }[role] ?? '/'
}
