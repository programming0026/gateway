import { version } from '../../../package.json';

/**
 * Version of the console. It is read from `package.json` at build time, so it is always the one of that
 * file: to publish another version change it there (`npm version <x.y.z> --no-git-tag-version`).
 */
export const APP_VERSION: string = version;
