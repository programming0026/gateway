import { TestBed } from '@angular/core/testing';
import { Pager, pageRangeLabel } from './pager';

describe('pageRangeLabel', () => {
  it('describes the first, a middle and the last (partial) page', () => {
    expect(pageRangeLabel(0, 10, 482)).toBe('1 - 10 of 482');
    expect(pageRangeLabel(2, 10, 482)).toBe('21 - 30 of 482');
    expect(pageRangeLabel(48, 10, 482)).toBe('481 - 482 of 482');
  });

  it('handles an empty list', () => {
    expect(pageRangeLabel(0, 10, 0)).toBe('0 of 0');
  });
});

describe('Pager', () => {
  function create(page: number, size: number, total: number) {
    const fixture = TestBed.createComponent(Pager);
    fixture.componentRef.setInput('page', page);
    fixture.componentRef.setInput('size', size);
    fixture.componentRef.setInput('total', total);
    return fixture;
  }

  it('disables the previous button on the first page and the next one on the last', async () => {
    const first = create(0, 10, 25);
    await first.whenStable();
    const [previous, next] = Array.from(
      first.nativeElement.querySelectorAll('button'),
    ) as HTMLButtonElement[];
    expect(previous.disabled).toBe(true);
    expect(next.disabled).toBe(false);

    const last = create(2, 10, 25);
    await last.whenStable();
    const buttons = Array.from(
      last.nativeElement.querySelectorAll('button'),
    ) as HTMLButtonElement[];
    expect(buttons[0].disabled).toBe(false);
    expect(buttons[1].disabled).toBe(true);
  });

  it('emits the requested page', async () => {
    const fixture = create(1, 10, 50);
    const pages: number[] = [];
    fixture.componentInstance.pageChange.subscribe((page) => pages.push(page));
    await fixture.whenStable();

    const [previous, next] = Array.from(
      fixture.nativeElement.querySelectorAll('button'),
    ) as HTMLButtonElement[];
    previous.click();
    next.click();

    expect(pages).toEqual([0, 2]);
  });
});
