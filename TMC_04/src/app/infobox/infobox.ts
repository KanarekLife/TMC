import { Component, Input } from '@angular/core';
import { DecimalPipe } from '@angular/common';

@Component({
  selector: 'app-infobox',
  imports: [DecimalPipe],
  templateUrl: './infobox.html',
  styleUrl: './infobox.css',
})
export class Infobox {
  @Input() position: [number, number] = [0, 0];
}
