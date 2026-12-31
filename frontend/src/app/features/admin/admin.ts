import { rxResource } from '@angular/core/rxjs-interop';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { AdminApi } from '../../core/admin/admin.api';
import { I18nService } from '../../core/i18n/i18n.service';
import { ActivitiesPanel } from './activities-panel';
import { SchedulePanel } from './schedule-panel';
import { UsersPanel } from './users-panel';

/** Administration: the activity catalogue, scheduling and people. Admins only. */
@Component({
  selector: 'app-admin',
  imports: [ActivitiesPanel, SchedulePanel, UsersPanel],
  templateUrl: './admin.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Admin {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);

  protected readonly activities = rxResource({ stream: () => this.api.activities() });
  protected readonly rooms = rxResource({ stream: () => this.api.rooms() });
  protected readonly users = rxResource({ stream: () => this.api.users() });

  /** The largest room: no activity can have a bigger default capacity. */
  protected readonly maxCapacity = computed(() =>
    this.rooms.hasValue() ? Math.max(0, ...this.rooms.value().map((room) => room.maxCapacity)) : 0,
  );
}
