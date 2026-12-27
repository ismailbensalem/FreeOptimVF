// Outils communs aux tests de bout en bout.
import { expect } from '@playwright/test'

export const MDP_DEMO = 'ENSIASD2026'
export const ADMIN = 'ENSIASD@admin.com'
export const CHARGEUR = 'ENSIASD@CHARGEUR.com'
export const TRANSPORTEUR = 'ENSIASD@TRANSPORTEUR.com'

/** Date locale (Africa/Casablanca) décalée de n jours, au format AAAA-MM-JJ. */
export function jour(n) {
  const d = new Date(new Date().toLocaleString('en-US', { timeZone: 'Africa/Casablanca' }))
  d.setDate(d.getDate() + n)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

export const unique = () => Date.now().toString(36).toUpperCase().slice(-6)

/**
 * Surveille la console et les erreurs JavaScript de la page. Les échecs de chargement des tuiles
 * OpenStreetMap (réseau extérieur) ne sont pas comptés comme des erreurs de l'application.
 */
export function surveillerConsole(page) {
  const erreurs = []
  page.on('console', (m) => {
    if (m.type() !== 'error') return
    const texte = m.text()
    if (/tile\.openstreetmap\.org/.test(texte) || /Failed to load resource/.test(texte)) return
    erreurs.push(texte)
  })
  page.on('pageerror', (e) => erreurs.push(`pageerror: ${e.message}`))
  page.on('response', (r) => {
    if (r.url().includes('/api/') && r.status() >= 500) erreurs.push(`HTTP ${r.status()} ${r.url()}`)
  })
  return erreurs
}

export async function connexion(page, email, motDePasse = MDP_DEMO) {
  await page.goto('/connexion')
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Mot de passe').fill(motDePasse)
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(page.getByRole('button', { name: 'Se déconnecter' })).toBeVisible()
}

export async function deconnexion(page) {
  await page.getByRole('button', { name: 'Se déconnecter' }).click()
  await expect(page.getByText('Vous êtes déconnecté.')).toBeVisible()
}

/** Lien du menu de navigation principal (nom exact). */
export const menu = (page, nom) => page.getByRole('navigation', { name: 'Navigation principale' }).getByRole('link', { name: nom, exact: true })

/** Appels API directs (préparation de données) avec un jeton. */
export async function jeton(request, email, motDePasse = MDP_DEMO) {
  const r = await request.post('/api/auth/login', { data: { email, motDePasse } })
  expect(r.status(), await r.text()).toBe(200)
  return (await r.json()).token
}

export async function api(request, jetonValeur, methode, chemin, data) {
  const r = await request.fetch(`/api${chemin}`, {
    method: methode,
    headers: jetonValeur ? { Authorization: `Bearer ${jetonValeur}` } : {},
    data,
  })
  return { status: r.status(), corps: await r.json().catch(() => null) }
}

/** Les pièces CAMION obligatoires créées par d'autres tests rendraient tout camion incompatible (critère C6). */
export async function neutraliserPiecesCamion(request, jetonAdmin) {
  const types = (await api(request, jetonAdmin, 'GET', '/admin/document-types')).corps
  for (const t of types.filter((x) => x.cible === 'CAMION' && x.obligatoire && x.actif)) {
    await api(request, jetonAdmin, 'PUT', `/admin/document-types/${t.id}`, { libelle: t.libelle, obligatoire: false, actif: true })
  }
}

/** Sélectionne dans la liste déroulante associée au libellé l'option dont le texte contient `texte`. */
export async function choisir(page, libelle, texte) {
  const select = page.getByLabel(libelle)
  await expect(select.locator('option', { hasText: texte }).first()).toBeAttached()
  const valeur = await select.locator('option', { hasText: texte }).first().getAttribute('value')
  await select.selectOption(valeur)
}
