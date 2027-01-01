import { TestBed } from '@angular/core/testing';
import { provideI18n } from './app/core/i18n/transloco.provider';

// Every test gets the same translation setup as the app.
beforeEach(() => TestBed.configureTestingModule({ providers: [provideI18n()] }));
