export interface RoomPhoto {
  src: string;
  alt: string;
}

/** Pictures per room type (public/img/rooms). Drawn placeholders for now; swap in photos with the same names. */
const PHOTOS: Record<string, string[]> = {
  GVK: ['King bed facing the Gulf', 'Sunset from the private balcony', 'Bathroom with soaking tub'],
  BDQ: ['Two queen beds', 'Steps from the sand', 'Family bathroom'],
  BVS: ['Bedroom and lounge', 'Separate living room', 'Sunset over the bay'],
  PHS: ['Top-floor bedroom', 'Private plunge pool on the terrace', 'Wraparound living space'],
};

export function photosFor(code: string): RoomPhoto[] {
  return (PHOTOS[code] ?? []).map((alt, i) => ({ src: `/img/rooms/${code.toLowerCase()}-${i + 1}.svg`, alt }));
}
