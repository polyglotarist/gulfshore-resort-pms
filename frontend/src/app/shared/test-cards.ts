/** The mock payment gateway's cards: no real card is ever used. */
export const TEST_CARDS = [
  { token: 'tok_visa', label: 'Test card: approves', last4: '4242' },
  { token: 'tok_decline', label: 'Test card: declines', last4: '0002' },
];
