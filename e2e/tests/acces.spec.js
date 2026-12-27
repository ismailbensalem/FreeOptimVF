// Accès interdits entre rôles (interface) et entre entreprises (API). La barrière réelle est côté serveur.
import { expect, test } from '@playwright/test'
import { ADMIN, CHARGEUR, TRANSPORTEUR, api, connexion, jeton } from './outils.js'

test('un visiteur est renvoyé vers la connexion', async ({ page }) => {
  for (const chemin of ['/chargeur', '/transporteur/camions', '/admin', '/missions/1']) {
    await page.goto(chemin)
    await expect(page).toHaveURL(/\/connexion$/)
  }
})

test('chaque rôle est bloqué hors de son espace (interface)', async ({ page }) => {
  const cas = [
    [CHARGEUR, ['/admin', '/admin/utilisateurs', '/transporteur/camions', '/transporteur/offres']],
    [TRANSPORTEUR, ['/admin/entreprises', '/chargeur/demandes', '/chargeur/demandes/nouvelle']],
    [ADMIN, ['/chargeur/demandes', '/transporteur/camions']],
  ]
  for (const [compte, chemins] of cas) {
    await connexion(page, compte)
    for (const chemin of chemins) {
      await page.goto(chemin)
      await expect(page.getByRole('heading', { name: 'Accès interdit' }), `${compte} → ${chemin}`).toBeVisible()
    }
    await page.getByRole('button', { name: 'Se déconnecter' }).click()
  }
})

test('le serveur refuse les accès entre rôles, même sans passer par l’interface', async ({ request }) => {
  const jChargeur = await jeton(request, CHARGEUR)
  const jTransporteur = await jeton(request, TRANSPORTEUR)
  expect((await api(request, jChargeur, 'GET', '/admin/pilotage/dashboard')).status).toBe(403)
  expect((await api(request, jTransporteur, 'GET', '/admin/companies')).status).toBe(403)
  expect((await api(request, jChargeur, 'GET', '/trucks')).status).toBe(403)
  expect((await api(request, jTransporteur, 'POST', '/transport-requests', {})).status).toBe(403)
  expect((await api(request, null, 'GET', '/missions')).status).toBe(401)
})
