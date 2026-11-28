/** What the form has to do with a field that fills itself from a URL. */
export type AutoFillAction = 'load' | 'clear' | 'none';

/** What the form remembers of such a field. */
export interface AutoFillState {
  /** Whether the condition of the field was true the last time it was checked. */
  active: boolean;
  /** The text the form put in the field itself, or null when it did not. */
  filled: string | null;
}

/** The state before anything was checked. */
export const INITIAL_AUTO_FILL_STATE: AutoFillState = { active: false, filled: null };

/**
 * Decides what to do when the condition of a field that fills itself is checked again:
 * - it just became true: load the text, but only into an EMPTY field (what the user typed is never replaced);
 * - it just became false: empty the field only if it still has the text the form put there (a text of the
 *   user stays), so for example a public key does not remain in a field that now takes a secret;
 * - otherwise nothing: in particular, a field the user emptied is not filled again.
 *
 * @param state     what the form remembers of the field
 * @param nowActive whether the condition is true now
 * @param current   the text of the field now
 * @returns the action to run
 */
export function autoFillAction(
  state: AutoFillState,
  nowActive: boolean,
  current: string,
): AutoFillAction {
  if (nowActive && !state.active) {
    return current.trim() === '' ? 'load' : 'none';
  }
  if (!nowActive && state.active) {
    return state.filled !== null && current === state.filled ? 'clear' : 'none';
  }
  return 'none';
}
