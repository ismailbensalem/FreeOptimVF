// Tests de bout en bout dans un vrai navigateur (Microsoft Edge installé sur le poste : aucun téléchargement).
// Prérequis : WildFly démarré (scripts\start-wildfly.ps1, de préférence avec -Test) et `npm run dev` dans frontend/.
import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './tests',
  timeout: 120_000,
  expect: { timeout: 10_000 },
  workers: 1,            // les scénarios partagent les comptes de démonstration : exécution séquentielle
  retries: 0,
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'rapport' }]],
  use: {
    baseURL: process.env.FRETOPTIM_URL ?? 'http://localhost:5173',
    channel: 'msedge',
    headless: true,
    locale: 'fr-FR',
    timezoneId: 'Africa/Casablanca',
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
  },
  outputDir: 'resultats',
})
