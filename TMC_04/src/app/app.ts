import { Component } from '@angular/core';
import { Map } from './map/map';
import { Infobox } from './infobox/infobox';

@Component({
  selector: 'app-root',
  imports: [Map, Infobox],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  position: [number, number] = [18.3, 54.5];

  appPositionChanged(pos: [number, number]): void {
    this.position = pos;
  }
}
