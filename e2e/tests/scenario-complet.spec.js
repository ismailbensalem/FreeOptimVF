// Scénario de référence du cahier (section 1.3) joué dans le navigateur avec les trois comptes ENSIASD :
// 12 t de tomates d'Agadir à Casablanca, camion frigorifique de 20 t, matching, offre, acceptation,
// mission, livraison, évaluation.
import { expect, test } from '@playwright/test'
import { ADMIN, CHARGEUR, TRANSPORTEUR, api, choisir, connexion, deconnexion, jeton, jour, menu, neutraliserPiecesCamion, surveillerConsole, unique } from './outils.js'

test('scénario complet : tomates Agadir → Casablanca', async ({ page, request }) => {
  const erreurs = surveillerConsole(page)
  page.on('dialog', (d) => d.accept())
  const u = unique()
  const marchandise = `Tomates E2E ${u}`
  const immat = `${u}-E-1`

  // Préparation (API) : pièces camion non bloquantes en base de test, chauffeur vérifié par l'admin.
  const jAdmin = await jeton(request, ADMIN)
  await neutraliserPiecesCamion(request, jAdmin)
  const jTransporteur = await jeton(request, TRANSPORTEUR)
  const chauffeur = await api(request, jTransporteur, 'POST', '/drivers', {
    nom: 'Amrani', prenom: 'Said', numeroIdentite: `JB${u}`, numeroPermis: `P${u}`, categoriePermis: 'CE', expirationPermis: jour(700),
  })
  expect(chauffeur.status).toBe(201)
  expect((await api(request, jAdmin, 'POST', `/admin/drivers/${chauffeur.corps.id}/validate`)).status).toBe(200)

  // 1. Transporteur : camion frigorifique de 20 t et disponibilité à Agadir
  await connexion(page, TRANSPORTEUR)
  await menu(page, 'Camions').click()
  await page.getByLabel('Immatriculation').fill(immat)
  await choisir(page, 'Type de camion', 'frigorifique')
  await choisir(page, 'Ville actuelle', 'Agadir')
  await page.getByLabel('Capacité utile').fill('20000')
  await page.getByLabel('Volume').fill('60')
  await page.getByRole('button', { name: 'Ajouter le camion' }).click()
  await expect(page.getByText(`Camion ${immat} ajouté.`)).toBeVisible()

  await menu(page, 'Disponibilités').click()
  await choisir(page, 'Camion', immat)
  await page.getByLabel('Du *', { exact: true }).fill(jour(0))
  await page.getByLabel('Au *', { exact: true }).fill(jour(5))
  await page.getByRole('button', { name: 'Publier' }).click()
  await expect(page.getByText('Disponibilité publiée.')).toBeVisible()
  await deconnexion(page)

  // 2. Chargeur : publication de la demande (formulaire en 3 étapes)
  await connexion(page, CHARGEUR)
  await menu(page, 'Nouvelle demande').click()
  await choisir(page, 'Catégorie de marchandise', 'périssable')
  await page.getByLabel('Description de la marchandise').fill(marchandise)
  await page.getByLabel('Poids (kg)').fill('12000')
  await choisir(page, 'Type de camion exigé', 'frigorifique')
  await page.getByRole('button', { name: 'Suivant' }).click()
  await choisir(page, 'Ville de départ', 'Agadir')
  await choisir(page, "Ville d'arrivée", 'Casablanca')
  await page.getByLabel('Date de chargement').fill(jour(2))
  await page.getByRole('button', { name: 'Suivant' }).click()
  await expect(page.getByText('Agadir → Casablanca')).toBeVisible()
  await page.getByRole('button', { name: 'Publier la demande' }).click()
  await expect(page.getByText(`Demande « ${marchandise} » publiée.`)).toBeVisible()
  await deconnexion(page)

  // 3. Transporteur : matching expliqué et offre
  await connexion(page, TRANSPORTEUR)
  await menu(page, 'Demandes compatibles').click()
  const carte = page.locator('article.carte-demande', { hasText: marchandise })
  await expect(carte).toBeVisible()
  await carte.getByRole('button', { name: 'Voir le détail et proposer un prix' }).click()
  const evaluation = carte.locator('.evaluation', { hasText: immat })
  await expect(evaluation.locator('.badge', { hasText: 'Compatible' })).toBeVisible()
  await expect(evaluation.locator('li.critere-ok', { hasText: 'Capacité' })).toBeVisible()
  await choisir(page, 'Camion proposé', immat)
  await page.getByLabel('Prix (MAD)').fill('4500')
  await page.getByRole('button', { name: "Envoyer l'offre" }).click()
  await expect(page.getByText(`Offre envoyée pour « ${marchandise} »`)).toBeVisible()
  await deconnexion(page)

  // 4. Chargeur : comparaison et acceptation (une seule transaction, mission créée)
  await connexion(page, CHARGEUR)
  await menu(page, 'Mes demandes').click()
  const ligne = page.locator('tbody tr', { hasText: marchandise })
  await ligne.getByRole('button', { name: 'Détail' }).click()
  const offre = page.locator('tbody tr', { hasText: '4 500 MAD' }).first()
  await offre.getByRole('button', { name: 'Accepter' }).click()
  await expect(page.getByText(/mission #\d+ créée/)).toBeVisible()
  await deconnexion(page)

  // 5. Transporteur : chauffeur, chargement, transit (carte avec position simulée), livraison
  await connexion(page, TRANSPORTEUR)
  await menu(page, 'Missions').click()
  await page.locator('tbody tr', { hasText: marchandise }).getByRole('link', { name: 'Suivre' }).click()
  await choisir(page, "Chauffeur (vérifié par l'admin)", 'Said Amrani')
  await page.getByRole('button', { name: 'Affecter' }).click()
  await expect(page.getByText('Chauffeur affecté.')).toBeVisible()
  await page.getByRole('button', { name: 'Déclarer : chargée' }).click()
  await expect(page.getByText('Mission passée au statut « Chargée ».')).toBeVisible()
  await page.getByRole('button', { name: 'Déclarer : en transit' }).click()
  await expect(page.getByText('Mission passée au statut « En transit ».')).toBeVisible()
  await expect(page.getByText(/Position\s+simulée/).first()).toBeVisible()
  await expect(page.locator('.leaflet-container')).toBeVisible()
  await page.getByRole('button', { name: 'Déclarer : livrée' }).click()
  await expect(page.getByText('Mission passée au statut « Livrée ».')).toBeVisible()
  const urlMission = page.url()
  await deconnexion(page)

  // 6. Chargeur : évaluation (RM6) puis clôture
  await connexion(page, CHARGEUR)
  await page.goto(urlMission)
  await page.getByRole('radio', { name: '5 sur 5' }).click()
  await page.getByLabel('Commentaire', { exact: true }).last().fill('Marchandise livrée fraîche, merci.')
  await page.getByRole('button', { name: "Envoyer l'évaluation" }).click()
  await expect(page.getByText('Merci : votre évaluation est enregistrée.')).toBeVisible()
  await page.getByRole('button', { name: 'Confirmer la réception et clôturer' }).click()
  await expect(page.getByText('Mission passée au statut « Clôturée ».')).toBeVisible()
  await expect(page.locator('ol.historique li')).toHaveCount(5)
  await expect(page.getByText('Évaluation du transporteur')).toBeVisible()

  expect(erreurs, erreurs.join('\n')).toEqual([])
})
