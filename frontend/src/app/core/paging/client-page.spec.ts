import { signal } from '@angular/core';
import { clientPage } from './client-page';

describe('clientPage', () => {
  it('shows a page at a time', () => {
    const list = clientPage(() => [1, 2, 3, 4, 5], 2);

    expect(list.pages()).toBe(3);
    expect(list.visible()).toEqual([1, 2]);
    list.go(2);
    expect(list.visible()).toEqual([5]);
  });

  it('never stays on a page that no longer exists', () => {
    const items = signal([1, 2, 3, 4, 5]);
    const list = clientPage(items, 2);
    list.go(2);

    items.set([1, 2]);

    expect(list.page()).toBe(0);
    expect(list.visible()).toEqual([1, 2]);
  });

  it('has one empty page when there is nothing', () => {
    const list = clientPage(() => [], 10);

    expect(list.pages()).toBe(1);
    expect(list.visible()).toEqual([]);
  });
});
