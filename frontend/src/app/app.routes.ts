import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guard';
import { rolesFor } from './core/nav';

export const routes: Routes = [
  { path: 'login', title: 'Log in · Gulfshore', loadComponent: () => import('./login/login').then((m) => m.Login) },
  {
    // the guest-facing booking site: its own layout, no staff screens
    path: 'stay',
    loadComponent: () => import('./stay/stay-layout').then((m) => m.StayLayout),
    children: [
      { path: '', title: 'Rooms & rates · Gulfshore Resort', loadComponent: () => import('./stay/stay-search').then((m) => m.StaySearchPage) },
      { path: 'signin', title: 'Sign in · Gulfshore Resort', loadComponent: () => import('./stay/guest-signin').then((m) => m.GuestSignIn) },
      {
        path: 'checkout',
        title: 'Book your stay · Gulfshore Resort',
        canActivate: [guestGuard],
        loadComponent: () => import('./stay/checkout').then((m) => m.Checkout),
      },
      { path: 'trips', title: 'My trips · Gulfshore Resort', canActivate: [guestGuard], loadComponent: () => import('./stay/my-trips').then((m) => m.MyTrips) },
      {
        path: 'room-service',
        title: 'Room service · Gulfshore Resort',
        canActivate: [guestGuard],
        loadComponent: () => import('./stay/room-service').then((m) => m.RoomService),
      },
      {
        path: 'receipts/:id',
        title: 'Receipt · Gulfshore Resort',
        canActivate: [guestGuard],
        data: { guest: true },
        loadComponent: () => import('./receipts/order-receipt').then((m) => m.OrderReceipt),
      },
    ],
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      {
        path: '',
        title: 'Dashboard · Gulfshore',
        loadComponent: () => import('./dashboard/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'availability',
        title: 'Availability · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/availability') },
        loadComponent: () => import('./availability/availability').then((m) => m.Availability),
      },
      {
        path: 'guests',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/guests') },
        children: [
          { path: '', title: 'Guests · Gulfshore', loadComponent: () => import('./guests/guest-list').then((m) => m.GuestList) },
          { path: 'new', title: 'New guest · Gulfshore', loadComponent: () => import('./guests/guest-form').then((m) => m.GuestForm) },
          { path: ':id', title: 'Guest · Gulfshore', loadComponent: () => import('./guests/guest-detail').then((m) => m.GuestDetail) },
          { path: ':id/edit', title: 'Edit guest · Gulfshore', loadComponent: () => import('./guests/guest-form').then((m) => m.GuestForm) },
        ],
      },
      {
        path: 'book',
        title: 'New booking · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/book') },
        loadComponent: () => import('./booking/booking').then((m) => m.Booking),
      },
      {
        path: 'front-desk',
        title: 'Front desk · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/front-desk') },
        loadComponent: () => import('./front-desk/front-desk').then((m) => m.FrontDesk),
      },
      {
        path: 'reservations/:id/folio',
        title: 'Folio · Gulfshore',
        canActivate: [roleGuard],
        // the outlets post charges to a folio too (the API allows them)
        data: { roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST', 'CONCIERGE', 'FNB_STAFF', 'SPA_STAFF'] },
        loadComponent: () => import('./folio/folio').then((m) => m.FolioPage),
      },
      {
        path: 'reservations/:id',
        title: 'Reservation · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/guests') },
        loadComponent: () => import('./reservations/reservation-detail').then((m) => m.ReservationDetail),
      },
      {
        path: 'housekeeping',
        title: 'Housekeeping · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/housekeeping') },
        loadComponent: () => import('./housekeeping/housekeeping').then((m) => m.Housekeeping),
      },
      {
        path: 'dining',
        title: 'Dining · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/dining') },
        loadComponent: () => import('./dining/dining').then((m) => m.Dining),
      },
      {
        path: 'receipts/orders/:id',
        title: 'Receipt · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST', 'FNB_STAFF'] },
        loadComponent: () => import('./receipts/order-receipt').then((m) => m.OrderReceipt),
      },
      {
        path: 'rooms',
        title: 'Rooms · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/rooms') },
        loadComponent: () => import('./rooms/rooms').then((m) => m.Rooms),
      },
      {
        path: 'staff',
        title: 'Staff · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/staff') },
        loadComponent: () => import('./staff/staff').then((m) => m.Staff),
      },
      {
        path: 'my-shifts',
        title: 'My shifts · Gulfshore',
        loadComponent: () => import('./my-shifts/my-shifts').then((m) => m.MyShifts),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
