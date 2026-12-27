import { useEffect, useState } from 'react'
import { api } from '../api/client.js'
import { Alerte, Chargement, dateHeure, Vide } from '../components/ui.jsx'

const TAILLE = 20

export default function AdminAudit() {
  const [page, setPage] = useState(0)
  const [donnees, setDonnees] = useState(null)
  const [erreur, setErreur] = useState(null)

  useEffect(() => {
    setDonnees(null)
    setErreur(null)
    api(`/admin/audit?page=${page}&size=${TAILLE}`).then(setDonnees).catch(setErreur)
  }, [page])

  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / TAILLE)) : 1

  return (
    <section>
      <div className="titre-page"><h1>Journal d'audit</h1></div>
      <p className="note">Opérations sensibles, de la plus récente à la plus ancienne. Ce journal n'est jamais modifié.</p>
      {erreur && <Alerte titre="Chargement impossible">{erreur.message}</Alerte>}
      {!donnees && !erreur && <Chargement />}
      {donnees && donnees.items.length === 0 && <Vide>Aucune opération enregistrée.</Vide>}
      {donnees && donnees.items.length > 0 && (
        <>
          <div className="tableau-conteneur">
            <table className="tableau">
              <thead>
                <tr><th>Date</th><th>Auteur</th><th>Action</th><th>Objet</th><th>Détails</th></tr>
              </thead>
              <tbody>
                {donnees.items.map((a) => (
                  <tr key={a.id}>
                    <td className="nowrap">{dateHeure(a.dateHeure)}</td>
                    <td>{a.auteur}</td>
                    <td><code>{a.action}</code></td>
                    <td>{a.typeObjet}{a.objetId ? ` #${a.objetId}` : ''}</td>
                    <td>{a.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="pagination">
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page === 0}
                    onClick={() => setPage(page - 1)}>Précédent</button>
            <span>Page {page + 1} / {pages}</span>
            <button type="button" className="bouton bouton-secondaire bouton-petit" disabled={page + 1 >= pages}
                    onClick={() => setPage(page + 1)}>Suivant</button>
          </div>
        </>
      )}
    </section>
  )
}
