import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CalendarSession } from '../../core/api/session.model';
import { Availability, MyBooking } from '../../core/booking/booking.model';
import { SessionCard } from './session-card';

const FUTURE = new Date(Date.now() + 5 * 24 * 3600 * 1000);

const session: CalendarSession = {
  instructorId: 'i1',
  id: 's1',
  activityName: 'Vinyasa Yoga',
  startsAt: FUTURE,
  endsAt: new Date(FUTURE.getTime() + 3600 * 1000),
  capacity: 6,
  cancelled: false,
  activityDescription: 'Slow flow.',
  instructorName: 'Clara Vidal',
  hasInstructions: false,
};

describe('SessionCard', () => {
  let fixture: ComponentFixture<SessionCard>;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ imports: [SessionCard], providers: [provideRouter([])] });
    fixture = TestBed.createComponent(SessionCard);
  });

  function render(inputs: {
    session?: CalendarSession;
    availability?: Availability;
    booking?: MyBooking;
    authenticated?: boolean;
    isAdmin?: boolean;
    canManage?: boolean;
    leads?: boolean;
    busy?: boolean;
    error?: 'errorTooLate' | null;
  }): HTMLElement {
    fixture.componentRef.setInput('session', inputs.session ?? session);
    fixture.componentRef.setInput('availability', inputs.availability);
    fixture.componentRef.setInput('booking', inputs.booking);
    fixture.componentRef.setInput('authenticated', inputs.authenticated ?? true);
    fixture.componentRef.setInput('isAdmin', inputs.isAdmin ?? false);
    fixture.componentRef.setInput('canManage', inputs.canManage ?? false);
    fixture.componentRef.setInput('leads', inputs.leads ?? false);
    fixture.componentRef.setInput('busy', inputs.busy ?? false);
    fixture.componentRef.setInput('error', inputs.error ?? null);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const buttons = (root: HTMLElement) =>
    Array.from(root.querySelectorAll<HTMLButtonElement>('button'));
  const mine = (status: MyBooking['status']): MyBooking => ({
    id: 'b1',
    sessionId: 's1',
    startsAt: '',
    activityName: 'Yoga',
    waitlistPosition: status === 'WAITLISTED' ? 3 : null,
    status,
  });
  const counts = (confirmed: number, waiting = 0): Availability => ({
    sessionId: 's1',
    confirmed,
    waiting,
  });

  it('shows the free spots when there is room', () => {
    const root = render({ availability: counts(2) });

    expect(root.textContent).toContain('Places lliures: 4');
  });

  it('falls back to the capacity while the counts are not known', () => {
    expect(render({}).textContent).toContain('Aforament: 6');
  });

  it('offers to book, and emits when pressed', () => {
    const root = render({ availability: counts(2) });
    const reserved = vi.fn();
    fixture.componentInstance.reserve.subscribe(reserved);

    buttons(root)[0].click();

    expect(buttons(root)[0].textContent).toContain('Reserva');
    expect(reserved).toHaveBeenCalledOnce();
  });

  it('does not offer booking to the person who leads the session', () => {
    const root = render({ availability: counts(2), leads: true });

    expect(buttons(root).some((b) => b.textContent!.includes('Reserva'))).toBe(false);
  });

  it('offers the waiting list when the session is full, and says how many wait', () => {
    const root = render({ availability: counts(6, 2) });

    expect(root.textContent).toContain('Completa');
    expect(root.textContent).toContain("Llista d'espera: 2");
    expect(buttons(root)[0].textContent).toContain("Apunta't a la llista d'espera");
  });

  it('sends visitors who are not signed in to the login page instead of offering to book', () => {
    const root = render({ authenticated: false, availability: counts(0) });

    expect(buttons(root)).toHaveLength(0);
    const link = root.querySelector('a[href^="/login"]')!;
    expect(link.textContent).toContain('Inicia la sessió per reservar');
    expect(link.getAttribute('href')).toContain('/login');
  });

  it('shows a confirmed booking and asks twice before cancelling it', () => {
    const root = render({ booking: mine('CONFIRMED'), availability: counts(1) });
    const cancelled = vi.fn();
    fixture.componentInstance.cancelBooking.subscribe(cancelled);

    expect(root.textContent).toContain('Reserva confirmada');
    buttons(root)[0].click();
    fixture.detectChanges();
    expect(cancelled).not.toHaveBeenCalled();
    expect(root.textContent).toContain('Segur que vols cancel·lar?');

    buttons(root)[0].click(); // "Sí, cancel·la"

    expect(cancelled).toHaveBeenCalledOnce();
  });

  it('lets the user change their mind about cancelling', () => {
    const root = render({ booking: mine('CONFIRMED') });
    buttons(root)[0].click();
    fixture.detectChanges();

    buttons(root)[1].click(); // "No"
    fixture.detectChanges();

    expect(root.textContent).not.toContain('Segur que vols cancel·lar?');
    expect(buttons(root)[0].textContent).toContain('Cancel·la la reserva');
  });

  it('shows the place in the waiting list with its own wording', () => {
    const root = render({ booking: mine('WAITLISTED'), availability: counts(6, 1) });

    expect(root.textContent).toContain('ets el número 3');
    expect(buttons(root)[0].textContent).toContain("Surt de la llista d'espera");
  });

  it('disables the actions while a request is running', () => {
    const root = render({ busy: true, availability: counts(0) });

    expect(buttons(root)[0].disabled).toBe(true);
  });

  it('explains what went wrong, as an alert', () => {
    const root = render({ booking: mine('CONFIRMED'), error: 'errorTooLate' });

    expect(root.querySelector('[role="alert"]')!.textContent).toContain('massa tard');
  });

  it('offers nothing for cancelled sessions or sessions that already started', () => {
    expect(buttons(render({ session: { ...session, cancelled: true } }))).toHaveLength(0);

    const started = { ...session, startsAt: new Date(Date.now() - 60_000) };
    fixture = TestBed.createComponent(SessionCard);
    expect(buttons(render({ session: started }))).toHaveLength(0);
  });

  it('does not offer cancelling the session to people who are not administrators', () => {
    const root = render({ availability: counts(1) });

    expect(root.textContent).not.toContain('Cancel·la la sessió');
  });

  it('lets an administrator cancel the whole session, after a warning', () => {
    const root = render({ isAdmin: true, availability: counts(1) });
    const cancelled = vi.fn();
    fixture.componentInstance.cancelSession.subscribe(cancelled);
    const named = (label: string) => buttons(root).find((b) => b.textContent?.includes(label))!;

    named('Cancel·la la sessió').click();
    fixture.detectChanges();
    expect(root.textContent).toContain('Es cancel·laran totes les reserves');
    expect(cancelled).not.toHaveBeenCalled();

    named('Sí, cancel·la la sessió').click();

    expect(cancelled).toHaveBeenCalledOnce();
  });

  it('links to the management page only for people who run the session', () => {
    expect(render({ availability: counts(1) }).querySelector('a[href="/sessions/s1"]')).toBeNull();

    const root = render({ canManage: true, availability: counts(1) });

    expect(root.querySelector('a[href="/sessions/s1"]')!.textContent).toContain('Gestiona');
  });

  it('links the title to the class detail and shows who leads it', () => {
    const root = render({});

    expect(root.querySelector('a.session__link')?.getAttribute('href')).toBe('/class/s1');
    expect(root.textContent).toContain('Clara Vidal');
  });
});
