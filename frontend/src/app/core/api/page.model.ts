/** One page of a longer list, as the server sends it. `page` starts at 0. */
export interface Page<T> {
  readonly items: readonly T[];
  readonly page: number;
  readonly size: number;
  readonly total: number;
  readonly pages: number;
}
