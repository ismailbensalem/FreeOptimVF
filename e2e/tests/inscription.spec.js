// Inscription d'une entreprise dans l'interface, puis validation par l'administrateur.
import { expect, test } from '@playwright/test'
import { ADMIN, choisir, connexion, deconnexion, surveillerConsole, unique } from './outils.js'

test('inscription d’un chargeur puis validation par l’admin', async ({ page }) => {
  const erreurs = surveillerConsole(page)
  page.on('dialog', (d) => d.accept())
  const u = unique()
  const email = `e2e.${u.toLowerCase()}@exemple.ma`
  const raison = `Coopérative E2E ${u}`

  await page.goto('/inscription')
  await page.getByText('Chargeur', { exact: true }).click()
  await page.getByLabel('Raison sociale').fill(raison)
  await page.getByLabel('Numéro RC').fill(`RC-E2E-${u}`)
  await page.getByLabel('Téléphone').fill('+212 661 000 000')
  await choisir(page, 'Ville *', 'Agadir')
  await page.getByLabel('Nom complet').fill('Fatima Test')
  await page.getByLabel('E-mail (identifiant)').fill(email)
  await page.locator('input[autocomplete="new-password"]').nth(0).fill('MotDePasse2026')
  await page.locator('input[autocomplete="new-password"]').nth(1).fill('MotDePasse2026')
  await page.getByRole('button', { name: "Envoyer l'inscription" }).click()
  await expect(page.getByText('Entreprise en attente de validation')).toBeVisible()

  // RM1 : la publication est bloquée tant que l'entreprise n'est pas validée
  await page.goto('/chargeur/demandes/nouvelle')
  await expect(page.getByText('Entreprise non validée')).toBeVisible()
  await deconnexion(page)

  await connexion(page, ADMIN)
  await page.goto('/admin/entreprises')
  await page.getByPlaceholder('Raison sociale ou n° RC').fill(raison)
  await page.getByRole('button', { name: 'Rechercher' }).click()
  await page.locator('tbody tr', { hasText: raison }).getByRole('button', { name: 'Examiner' }).click()
  await page.getByRole('button', { name: 'Valider', exact: true }).click()
  await page.getByRole('button', { name: 'Confirmer la validation' }).click()
  await expect(page.getByText(`${raison} : entreprise validée.`)).toBeVisible()
  await deconnexion(page)

  await connexion(page, email, 'MotDePasse2026')
  await expect(page.getByText('Entreprise validée', { exact: true })).toBeVisible()
  expect(erreurs, erreurs.join('\n')).toEqual([])
})
