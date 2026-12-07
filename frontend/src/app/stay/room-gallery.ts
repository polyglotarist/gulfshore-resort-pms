import { Component, computed, input, signal } from '@angular/core';
import { photosFor } from '../shared/room-photos';

/** A room type's pictures: one large, thumbnails to switch. */
@Component({
  selector: 'app-room-gallery',
  template: `
    @if (current(); as photo) {
      <img class="main" [src]="photo.src" [alt]="name() + ': ' + photo.alt" />
      <div class="thumbs" role="group" [attr.aria-label]="name() + ' pictures'">
        @for (p of photos(); track p.src; let i = $index) {
          <button type="button" [class.on]="i === index()" (click)="index.set(i)" [attr.aria-label]="'Show ' + p.alt" [attr.aria-pressed]="i === index()">
            <img [src]="p.src" alt="" />
          </button>
        }
      </div>
    }
  `,
  styles: `
    :host { display: block; }
    .main { display: block; width: 100%; aspect-ratio: 8 / 5; object-fit: cover; border-radius: 12px; }
    .thumbs { display: flex; gap: 6px; margin-top: 6px; }
    .thumbs button { padding: 0; border: 2px solid transparent; border-radius: 8px; background: none; cursor: pointer; width: 64px; }
    .thumbs button.on { border-color: var(--mat-sys-primary); }
    .thumbs img { display: block; width: 100%; aspect-ratio: 8 / 5; object-fit: cover; border-radius: 6px; }
  `,
})
export class RoomGallery {
  readonly code = input.required<string>();
  readonly name = input.required<string>();
  protected readonly photos = computed(() => photosFor(this.code()));
  protected readonly index = signal(0);
  protected readonly current = computed(() => this.photos()[this.index()] ?? null);
}
