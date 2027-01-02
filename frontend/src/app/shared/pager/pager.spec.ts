import { TestBed } from '@angular/core/testing';
import { Pager } from './pager';

describe('Pager', () => {
  function render(page: number, pages: number) {
    const fixture = TestBed.createComponent(Pager);
    fixture.componentRef.setInput('page', page);
    fixture.componentRef.setInput('pages', pages);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  it('shows nothing when everything fits on one page', () => {
    expect(render(0, 1).root.querySelector('nav')).toBeNull();
    expect(render(0, 0).root.querySelector('nav')).toBeNull();
  });

  it('says where you are and moves one page at a time', () => {
    const { fixture, root } = render(1, 3);
    const changed = vi.fn();
    fixture.componentInstance.pageChange.subscribe(changed);
    const [previous, next] = Array.from(root.querySelectorAll('button'));

    expect(root.textContent).toContain('2 de 3');
    previous.click();
    next.click();

    expect(changed.mock.calls).toEqual([[0], [2]]);
  });

  it('cannot go before the first page or after the last', () => {
    const first = render(0, 3).root.querySelectorAll('button');
    expect(first[0].disabled).toBe(true);
    expect(first[1].disabled).toBe(false);
    const last = render(2, 3).root.querySelectorAll('button');
    expect(last[1].disabled).toBe(true);
  });
});
