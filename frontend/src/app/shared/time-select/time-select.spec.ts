import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { TimeSelect } from './time-select';

@Component({
  imports: [ReactiveFormsModule, TimeSelect],
  template: `<app-time-select label="Start" [formControl]="control" />`,
})
class Host {
  readonly control = new FormControl('');
}

describe('TimeSelect', () => {
  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const [hours, minutes] = Array.from(root.querySelectorAll('select'));
    const pick = (select: HTMLSelectElement, value: string) => {
      select.value = value;
      select.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    };
    return { fixture, hours, minutes, pick, control: fixture.componentInstance.control };
  }

  it('offers only the quarter hours', () => {
    const { minutes } = setup();

    expect(Array.from(minutes.options).map((o) => o.value)).toEqual(['', '00', '15', '30', '45']);
  });

  it('gives the time once hour and minutes are chosen, and nothing before', () => {
    const { hours, minutes, pick, control } = setup();

    pick(minutes, '45');
    expect(control.value).toBe('');
    pick(hours, '18');
    expect(control.value).toBe('18:45');
  });

  it('puts the minutes on 00 when only the hour is chosen', () => {
    const { hours, pick, control } = setup();

    pick(hours, '09');

    expect(control.value).toBe('09:00');
  });

  it('shows the value it is given, rounding an odd minute down to the quarter', () => {
    const { fixture, hours, minutes, control } = setup();

    control.setValue('19:20');
    fixture.detectChanges();

    expect(hours.value).toBe('19');
    expect(minutes.value).toBe('15');
  });

  it('is disabled with its control', () => {
    const { fixture, hours, control } = setup();

    control.disable();
    fixture.detectChanges();

    expect(hours.disabled).toBe(true);
  });
});
