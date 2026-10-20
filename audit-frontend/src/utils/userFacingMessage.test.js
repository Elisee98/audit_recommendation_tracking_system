import { userFacingMessage } from './userFacingMessage';

describe('userFacingMessage', () => {
  it('strips error code and HTTP status from credential failures', () => {
    expect(userFacingMessage('Invalid email or password [INVALID_CREDENTIALS] (HTTP 401)'))
      .toBe('Invalid email or password');
  });

  it('strips bare HTTP status suffixes', () => {
    expect(userFacingMessage('Request failed (HTTP 502)')).toBe('Request failed');
  });

  it('removes multiple technical suffixes in one message', () => {
    expect(userFacingMessage('Something [BAD_REQUEST] (HTTP 400) [RETRY] (HTTP 500)'))
      .toBe('Something');
  });

  it('keeps plain messages untouched', () => {
    expect(userFacingMessage('This account has been deactivated. Please contact the administrator.'))
      .toBe('This account has been deactivated. Please contact the administrator.');
  });

  it('falls back when nothing usable remains', () => {
    expect(userFacingMessage('[SOMETHING] (HTTP 500)', 'Please try again.')).toBe('Please try again.');
    expect(userFacingMessage('', 'Please try again.')).toBe('Please try again.');
  });
});
