import { Component, EventEmitter, OnInit, Output } from '@angular/core';
import OlMap from 'ol/Map';
import OlView from 'ol/View';
import OlTileLayer from 'ol/layer/Tile';
import OlXYZ from 'ol/source/XYZ';
import VectorSource from 'ol/source/Vector';
import VectorLayer from 'ol/layer/Vector';
import Feature from 'ol/Feature';
import Point from 'ol/geom/Point';
import { fromLonLat, toLonLat } from 'ol/proj';

@Component({
  selector: 'app-map',
  imports: [],
  templateUrl: './map.html',
  styleUrl: './map.css',
})
export class Map implements OnInit {
  @Output() positionChanged = new EventEmitter<[number, number]>();

  ngOnInit(): void {
    const vectorSource = new VectorSource();
    const vectorLayer = new VectorLayer({ source: vectorSource });

    const tileLayer = new OlTileLayer({
      source: new OlXYZ({ url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png' }),
    });

    const view = new OlView({
      center: fromLonLat([18.3, 54.5]),
      zoom: 13,
    });

    const tmcMap = new OlMap({
      target: 'map',
      layers: [tileLayer, vectorLayer],
      view,
    });

    tmcMap.on('click', (event) => {
      const coord = tmcMap.getCoordinateFromPixel(event.pixel);
      tmcMap.getView().animate({ center: coord, duration: 1000 });
      vectorSource.addFeature(new Feature(new Point(coord)));
    });

    tmcMap.on('pointermove', (event) => {
      const lonLat = toLonLat(event.coordinate) as [number, number];
      this.positionChanged.emit(lonLat);
    });
  }
}
