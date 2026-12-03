import { Role } from '../app/core/api/models';

function base64Url(value: object): string {
  return btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
}

/** An unsigned JWT with the claims the Gulfshore backend issues. */
export function fakeToken(role: Role, email = `${role.toLowerCase()}@gulfshore.test`, expiresInSeconds = 7200): string {
  const exp = Math.floor(Date.now() / 1000) + expiresInSeconds;
  return `${base64Url({ alg: 'HS256' })}.${base64Url({ sub: email, roles: [role], exp })}.signature`;
}
