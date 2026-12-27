// Ouvre chaque page de la section 9.1 pour chaque rôle et contrôle : titre visible, pas d'erreur console,
// pas d'erreur serveur (HTTP 5xx), pas de message « Erreur interne ».
import { expect, test } from '@playwright/test'
import { ADMIN, CHARGEUR, TRANSPORTEUR, connexion, surveillerConsole } from './outils.js'

const PUBLIQUES = [
  ['/', /sans trajets à vide/],
  ['/connexion', /Connexion/],
  ['/inscription', /Inscrire mon entreprise/],
]

const PAGES = {
  [CHARGEUR]: [
    ['/chargeur', /Tableau de bord chargeur/],
    ['/chargeur/demandes/nouvelle', /Nouvelle demande de transport/],
    ['/chargeur/demandes', /Mes demandes/],
    ['/chargeur/missions', /Suivi de mes expéditions/],
    ['/chargeur/evaluations', /Mes évaluations/],
  ],
  [TRANSPORTEUR]: [
    ['/transporteur', /Tableau de bord transporteur/],
    ['/transporteur/demandes', /Demandes compatibles/],
    ['/transporteur/offres', /Mes offres/],
    ['/transporteur/missions', /Mes missions/],
    ['/transporteur/camions', /Mes camions/],
    ['/transporteur/chauffeurs', /Mes chauffeurs/],
    ['/transporteur/disponibilites', /Mes disponibilités/],
    ['/transporteur/evaluations', /Évaluations reçues/],
  ],
  [ADMIN]: [
    ['/admin', /Tableau de bord/],
    ['/admin/entreprises', /Validation des entreprises/],
    ['/admin/utilisateurs', /Utilisateurs/],
    ['/admin/demandes', /Demandes de transport/],
    ['/admin/supervision', /Supervision/],
    ['/admin/supervision?onglet=incidents', /Supervision/],
    ['/admin/supervision?onglet=notifications', /Supervision/],
    ['/admin/referentiels', /Référentiels/],
    ['/admin/referentiels?onglet=categories', /Référentiels/],
    ['/admin/audit', /Journal d'audit/],
  ],
}

test('pages publiques', async ({ page }) => {
  const erreurs = surveillerConsole(page)
  for (const [chemin, titre] of PUBLIQUES) {
    await page.goto(chemin)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(titre)
  }
  expect(erreurs, erreurs.join('\n')).toEqual([])
})

for (const [compte, pages] of Object.entries(PAGES)) {
  test(`toutes les pages de ${compte}`, async ({ page }) => {
    const erreurs = surveillerConsole(page)
    await connexion(page, compte)
    for (const [chemin, titre] of pages) {
      await page.goto(chemin)
      await expect(page.getByRole('heading', { level: 1 }), chemin).toHaveText(titre)
      await expect(page.locator('.spinner')).toHaveCount(0, { timeout: 15_000 })
      await expect(page.getByText('Erreur interne du serveur')).toHaveCount(0)
    }
    expect(erreurs, erreurs.join('\n')).toEqual([])
  })
}

test('affichage mobile sans débordement horizontal', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await connexion(page, CHARGEUR)
  for (const chemin of ['/chargeur', '/chargeur/demandes', '/chargeur/demandes/nouvelle']) {
    await page.goto(chemin)
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    const deborde = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth + 1)
    expect(deborde, `débordement horizontal sur ${chemin}`).toBe(false)
  }
})
