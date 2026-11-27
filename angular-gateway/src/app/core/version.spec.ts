import pkg from '../../../package.json';
import { APP_VERSION } from './version';

describe('APP_VERSION', () => {
  it('is the version of package.json', () => {
    expect(APP_VERSION).toBe(pkg.version);
  });

  it('is a semantic version', () => {
    expect(APP_VERSION).toMatch(/^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$/);
  });
});
