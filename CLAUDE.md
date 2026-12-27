# FretOptim – règles du projet

Plateforme web B2B qui met en relation chargeurs et transporteurs routiers (mini-projet Jakarta EE, ENSIASD 2026–2027).

## Sources de vérité
- Cahier des charges : fourni par l'enseignant, gardé en local dans `docs/` (non versionné).
- Décisions validées : `docs/DECISIONS.md`. En cas de conflit avec le cahier des charges, c'est `docs/DECISIONS.md` qui s'applique.
- Si une information manque ou se contredit : signaler le point et demander une décision avant d'implémenter.

## Règles techniques impératives
- Backend 100 % Jakarta EE sur WildFly : JAX-RS, JSON-B, EJB stateless, CDI, JPA, JTA, Bean Validation, Jakarta Security, Jakarta Mail. **Jamais Spring ni Spring Boot**, ni aucune alternative qui contourne Jakarta EE.
- Frontend React (SPA, REST JSON). Base PostgreSQL. Build Maven (WAR) et npm.
- **Pas de Docker** : tout s'installe et se lance en local.
- Ne jamais exposer les entités JPA dans l'API : utiliser des DTO.
- Montants en `BigDecimal`. Fuseau métier : `Africa/Casablanca`.
- Toutes les règles et transitions de statut sont contrôlées côté serveur. Le frontend n'est jamais une barrière de sécurité.
- Acceptation d'une offre dans une seule transaction, avec verrouillage (`@Version` ou équivalent). Un conflit renvoie HTTP 409.
- Les notifications sont envoyées après le commit et ne font jamais échouer l'opération métier.
- Aucun secret dans Git : variables d'environnement et `.env.example`.
- Interface en français.

## Règles de conduite
- N'inventer aucune règle métier et n'ajouter aucune fonctionnalité non validée.
- Ne jamais faire passer une fonctionnalité V2 en V1 (paiement, SMS, application mobile chauffeur, groupage/multi-arrêts, tarification par IA).
- Ne jamais présenter une simulation ou des données statiques comme une fonctionnalité réelle. La simulation de suivi doit être clairement indiquée.
- Travailler par lots validés. Avant chaque lot, annoncer les fichiers et les tests prévus. Après chaque lot, exécuter les tests et rapporter les résultats exacts.
- Ne pas annoncer « terminé » si les tests n'ont pas été exécutés ou échouent.
- Attendre l'accord explicite avant de créer ou de modifier du code.

## Remise (section 18 du cahier des charges)
- Comptes de test imposés, créés automatiquement, avec le mot de passe stocké haché :
  `ENSIASD@admin.com` (ADMIN), `ENSIASD@CHARGEUR.com` (CHARGEUR), `ENSIASD@TRANSPORTEUR.com` (TRANSPORTEUR), mot de passe `ENSIASD2026`.
- Les comptes CHARGEUR et TRANSPORTEUR sont rattachés à des entreprises déjà validées. Login insensible à la casse. Ces comptes ne doivent jamais être actifs en déploiement réel.
- Archive nommée `FretOptim` : code source (frontend, backend, migrations, scripts, README, `.env.example`) et fiche du projet remplie. Exclure `node_modules`, `target`, `dist` et les fichiers `.env`.
- Vidéo de démonstration (scénario Agadir → Casablanca, les trois rôles) sur le Drive de l'équipe, avec le lien indiqué dans la fiche.
- Cocher la liste de vérification de la section 18.6 avant le dépôt.
