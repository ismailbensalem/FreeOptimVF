import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api/client.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import { Alerte, BadgeStatut, Chargement, LIBELLES_ROLE, Vide } from '../../components/ui.jsx'

const TAILLE = 50

/** Utilisateurs : consultation et activation / désactivation (un compte désactivé ne peut plus se connecter). */
export default function AdminUtilisateurs() {
  const { utilisateur: moi } = useAuth()
  const [page, setPage] = useState(0)
  const [donnees, setDonnees] = useState(null)
  const [erreur, setErreur] = useState(null)
  const [message, setMessage] = useState(null)

  const charger = useCallback(() => {
    api(`/admin/pilotage/users?page=${page}&size=${TAILLE}`).then(setDonnees).catch((e) => setErreur(e.message))
  }, [page])
  useEffect(() => {
    charger()
  }, [charger])

  async function basculer(u) {
    if (u.actif && !window.confirm(`Désactiver le compte ${u.email} ? Il ne pourra plus se connecter.`)) return
    try {
      await api(`/admin/pilotage/users/${u.id}`, { method: 'PATCH', body: { actif: !u.actif } })
      setMessage(`${u.email} : compte ${u.actif ? 'désactivé' : 'réactivé'}.`)
      charger()
    } catch (e) {
      setErreur(e.message)
    }
  }

  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / TAILLE)) : 1
  return (
    <section>
      <div className="titre-page"><h1>Utilisateurs</h1></div>
      {message && <Alerte type="succes">{message}</Alerte>}
      {erreur && <Alerte>{erreur}</Alerte>}
      {!donnees && !erreur && <Chargement />}
      {donnees?.items.length === 0 && <Vide>Aucun utilisateur.</Vide>}
      {donnees?.items.length > 0 && (
        <>
          <div className="tableau-conteneur">
            <table className="tableau">
              <thead><tr><th>Nom</th><th>E-mail</th><th>Rôle</th><th>Entreprise</th><th>Compte</th><th><span className="sr-only">Actions</span></th></tr></thead>
              <tbody>
                {donnees.items.map((u) => (
                  <tr key={u.id} className={u.actif ? '' : 'ligne-inactive'}>
                    <td>{u.nomComplet}</td>
                    <td>{u.email}</td>
                    <td>{LIBELLES_ROLE[u.role]}</td>
                    <td>{u.entreprise ?? '—'}{u.statutEntreprise && <div><BadgeStatut statut={u.statutEntreprise} /></div>}</td>
                    <td>{u.actif ? 'Actif' : 'Désactivé'}</td>
                    <td>{u.id !== moi.id && (
                      <button type="button" className={`bouton bouton-petit ${u.actif ? 'bouton-danger' : 'bouton-secondaire'}`} onClick={() => basculer(u)}>
                        {u.actif ? 'Désactiver' : 'Réactiver'}
                      </button>
                    )}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="pagination">
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</button>
            <span>Page {page + 1} / {pages} — {donnees.total} utilisateur(s)</span>
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Suivant</button>
          </div>
        </>
      )}
    </section>
  )
}
