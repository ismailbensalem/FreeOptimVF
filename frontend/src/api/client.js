// Client HTTP unique vers l'API FretOptim (/api, redirigé vers WildFly par Vite).
// Toutes les erreurs sont converties en ApiError { status, code, message, details }.

export class ApiError extends Error {
  constructor(status, code, message, details = []) {
    super(message)
    this.status = status
    this.code = code
    this.details = details
  }

  /** Message d'erreur du champ donné (renvoyé par le serveur en 400 VALIDATION), ou undefined. */
  champ(nom) {
    return this.details.find((d) => d.champ === nom)?.message
  }
}

let jetonCourant = null
let surSessionExpiree = () => {}

export function definirJeton(jeton) {
  jetonCourant = jeton
}

/** Appelé quand le serveur répond 401 alors qu'un jeton était envoyé (jeton expiré ou révoqué). */
export function definirSurSessionExpiree(callback) {
  surSessionExpiree = callback
}

async function envoyer(chemin, method, body) {
  const headers = { Accept: 'application/json' }
  const estFormulaire = body instanceof FormData
  // Pour un FormData, le navigateur fixe lui-même Content-Type (multipart avec frontière).
  if (body !== undefined && !estFormulaire) headers['Content-Type'] = 'application/json'
  if (jetonCourant) headers.Authorization = `Bearer ${jetonCourant}`
  try {
    return await fetch(`/api${chemin}`, {
      method,
      headers,
      body: body === undefined ? undefined : estFormulaire ? body : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'RESEAU', 'Serveur injoignable. Vérifiez votre connexion ou réessayez plus tard.')
  }
}

/** Télécharge un fichier protégé (le jeton est envoyé) et l'ouvre dans la boîte « Enregistrer sous ». */
export async function telecharger(chemin, nomParDefaut = 'document') {
  const reponse = await envoyer(chemin, 'GET')
  if (!reponse.ok) await erreurDe(reponse)
  const blob = await reponse.blob()
  const url = URL.createObjectURL(blob)
  const lien = document.createElement('a')
  lien.href = url
  lien.download = nomParDefaut
  document.body.appendChild(lien)
  lien.click()
  lien.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}

export async function api(chemin, { method = 'GET', body } = {}) {
  const reponse = await envoyer(chemin, method, body)
  if (reponse.status === 204) return null
  if (!reponse.ok) await erreurDe(reponse)
  const estJson = (reponse.headers.get('content-type') || '').includes('application/json')
  return estJson ? reponse.json().catch(() => null) : null
}

/** Convertit une réponse en erreur ApiError (toujours lève une exception). */
async function erreurDe(reponse) {
  const estJson = (reponse.headers.get('content-type') || '').includes('application/json')
  const donnees = estJson ? await reponse.json().catch(() => null) : null

  if (reponse.status === 401 && jetonCourant) surSessionExpiree()
  if (donnees?.code) throw new ApiError(reponse.status, donnees.code, donnees.message, donnees.details || [])
  if (reponse.status === 502 || reponse.status === 504) {
    throw new ApiError(reponse.status, 'BACKEND_INJOIGNABLE', 'Le serveur FretOptim ne répond pas (WildFly est-il démarré ?).')
  }
  throw new ApiError(reponse.status, 'ERREUR', `Erreur inattendue du serveur (HTTP ${reponse.status}).`)
}
