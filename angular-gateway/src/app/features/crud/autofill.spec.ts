import { INITIAL_AUTO_FILL_STATE, autoFillAction } from './autofill';

describe('autoFillAction', () => {
  const idle = INITIAL_AUTO_FILL_STATE;
  const active = { active: true, filled: null };
  const filled = { active: true, filled: 'PEM TEXT' };

  it('loads when the condition becomes true and the field is empty', () => {
    expect(autoFillAction(idle, true, '')).toBe('load');
    expect(autoFillAction(idle, true, '   ')).toBe('load');
  });

  it('never replaces what the user typed', () => {
    expect(autoFillAction(idle, true, 'my own text')).toBe('none');
  });

  it('empties the field when the condition becomes false, if the text is the one the form put there', () => {
    expect(autoFillAction(filled, false, 'PEM TEXT')).toBe('clear');
  });

  it('keeps what the user wrote or changed when the condition becomes false', () => {
    expect(autoFillAction(filled, false, 'PEM TEXT edited')).toBe('none');
    expect(autoFillAction(active, false, 'typed by the user')).toBe('none');
    expect(autoFillAction(active, false, '')).toBe('none');
  });

  it('does nothing while the condition does not change', () => {
    expect(autoFillAction(idle, false, '')).toBe('none');
    // The user emptied the field on purpose: it is not filled again
    expect(autoFillAction(filled, true, '')).toBe('none');
    expect(autoFillAction(active, true, 'text')).toBe('none');
  });
});
