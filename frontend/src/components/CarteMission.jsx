import { useEffect } from 'react'
import { MapContainer, Marker, Polyline, Popup, TileLayer, useMap } from 'react-leaflet'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

// Icônes simples (pastilles) : évite de dépendre des images par défaut de Leaflet.
const pastille = (couleur, taille = 16) => L.divIcon({
  className: 'pastille-carte',
  html: `<span style="background:${couleur};width:${taille}px;height:${taille}px"></span>`,
  iconSize: [taille, taille],
  iconAnchor: [taille / 2, taille / 2],
})
const DEPART = pastille('#1f5fae')
const ARRIVEE = pastille('#1d6b35')
const CAMION = pastille('#b45309', 20)

/**
 * Position SIMULÉE du camion (décision D3 : pas de GPS réel) : calculée à partir du statut de la mission
 * et des dates prévues, le long d'une ligne droite départ → arrivée.
 */
export function positionSimulee(mission, maintenant = new Date()) {
  const a = [Number(mission.villeDepart.latitude), Number(mission.villeDepart.longitude)]
  const b = [Number(mission.villeArrivee.latitude), Number(mission.villeArrivee.longitude)]
  let t
  switch (mission.statut) {
    case 'ATTRIBUEE':
    case 'CHARGEE':
      t = 0
      break
    case 'EN_TRANSIT': {
      const debut = new Date(`${mission.dateDebut}T08:00:00`).getTime()
      const fin = new Date(`${mission.dateFin}T18:00:00`).getTime()
      t = fin > debut ? (maintenant.getTime() - debut) / (fin - debut) : 0.5
      t = Math.min(0.9, Math.max(0.1, t))
      break
    }
    case 'LIVREE':
    case 'CLOTUREE':
      t = 1
      break
    default:
      return null
  }
  return [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t]
}

function Cadrer({ points }) {
  const map = useMap()
  useEffect(() => {
    map.fitBounds(points, { padding: [40, 40] })
  }, [map, points])
  return null
}

/** Carte OpenStreetMap (D1) : trajet départ → arrivée (ligne droite, sans calcul d'itinéraire) et position simulée. */
export default function CarteMission({ mission }) {
  const depart = [Number(mission.villeDepart.latitude), Number(mission.villeDepart.longitude)]
  const arrivee = [Number(mission.villeArrivee.latitude), Number(mission.villeArrivee.longitude)]
  const camion = positionSimulee(mission)
  return (
    <div>
      <div className="carte-mission" role="region" aria-label="Carte du trajet">
        <MapContainer center={depart} zoom={6} scrollWheelZoom={false} style={{ height: '100%', width: '100%' }}>
          <TileLayer attribution='&copy; contributeurs <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
                     url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
          <Cadrer points={[depart, arrivee]} />
          <Polyline positions={[depart, arrivee]} pathOptions={{ color: '#1f5fae', dashArray: '6 8' }} />
          <Marker position={depart} icon={DEPART}><Popup>Départ : {mission.villeDepart.nom}</Popup></Marker>
          <Marker position={arrivee} icon={ARRIVEE}><Popup>Arrivée : {mission.villeArrivee.nom}</Popup></Marker>
          {camion && <Marker position={camion} icon={CAMION}><Popup>Position simulée (pas de GPS réel)</Popup></Marker>}
        </MapContainer>
      </div>
      <p className="alerte alerte-attention mention-simulation">
        ⚠ Position <strong>simulée</strong> d'après le statut de la mission et les dates prévues — aucun suivi GPS réel n'est utilisé.
        Le trait représente le trajet à vol d'oiseau, pas l'itinéraire routier.
      </p>
    </div>
  )
}
