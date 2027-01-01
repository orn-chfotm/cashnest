import { describe, expect, it } from 'vitest';
import { HttpStatus } from './httpStatus';

describe('HttpStatus', () => {
  it('has 413 PAYLOAD_TOO_LARGE and 503 SERVICE_UNAVAILABLE', () => {
    expect(HttpStatus).toMatchObject({ PAYLOAD_TOO_LARGE: 413, SERVICE_UNAVAILABLE: 503 });
  });
});
