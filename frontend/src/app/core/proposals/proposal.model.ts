export interface Proposal {
  readonly id: string;
  /** Sessions proposed together share this id; null for a single session. */
  readonly seriesId: string | null;
  readonly activityName: string;
  readonly instructorId: string;
  readonly instructorName: string | null;
  readonly startsAt: string;
  readonly endsAt: string;
  /** The number the instructor chose. */
  readonly capacity: number;
  readonly status: 'PENDING_APPROVAL' | 'REJECTED';
  readonly instructions: string | null;
  readonly rejectionReason: string | null;
  readonly repeats: 'ONCE' | 'WEEKLY' | 'MONTHLY';
  /** A series that goes on until somebody cancels it (only the next months are listed). */
  readonly openEnded: boolean;
}

/** The sessions of one proposal: a single one, or a whole series decided as one. */
export interface ProposalGroup {
  /** Any session of the group identifies it to the server. */
  readonly id: string;
  readonly activityName: string;
  readonly instructorId: string;
  readonly instructorName: string | null;
  readonly capacity: number;
  readonly status: Proposal['status'];
  readonly instructions: string | null;
  readonly rejectionReason: string | null;
  readonly startsAt: readonly Date[];
  readonly endsAt: Date;
  readonly repeats: Proposal['repeats'];
  readonly openEnded: boolean;
}

/** Puts the sessions of each series together, keeping the order of the first of each. */
export function groupProposals(proposals: readonly Proposal[]): ProposalGroup[] {
  const groups = new Map<string, Proposal[]>();
  for (const proposal of proposals) {
    const key = proposal.seriesId ?? proposal.id;
    groups.set(key, [...(groups.get(key) ?? []), proposal]);
  }
  return [...groups.values()].map((members) => {
    const first = members[0];
    return {
      id: first.id,
      activityName: first.activityName,
      instructorId: first.instructorId,
      instructorName: first.instructorName,
      capacity: first.capacity,
      status: first.status,
      instructions: first.instructions,
      rejectionReason: first.rejectionReason,
      startsAt: members.map((m) => new Date(m.startsAt)),
      endsAt: new Date(first.endsAt),
      repeats: first.repeats,
      openEnded: first.openEnded,
    };
  });
}

/**
 * What one person proposed in one go: the same activity, with the same conditions, on several
 * days of the week. Each day is a series of its own on the server; people decide on all of them
 * at once, so they are shown (and confirmed, rejected or withdrawn) together.
 */
export interface ProposalBundle {
  /** Identifies the bundle in lists: the id of its first series. */
  readonly id: string;
  /** One id per series, to send to the server. */
  readonly ids: readonly string[];
  readonly activityName: string;
  readonly instructorName: string | null;
  readonly capacity: number;
  readonly status: Proposal['status'];
  readonly instructions: string | null;
  readonly rejectionReason: string | null;
  /** The series, Monday first. */
  readonly schedules: readonly ProposalGroup[];
}

/** Puts together the series of the same proposal (same person, activity and conditions). */
export function bundleProposals(groups: readonly ProposalGroup[]): ProposalBundle[] {
  const bundles = new Map<string, ProposalGroup[]>();
  for (const group of groups) {
    const key = JSON.stringify([
      group.instructorId,
      group.activityName,
      group.capacity,
      group.status,
      group.instructions,
      group.rejectionReason,
      group.repeats,
      group.openEnded,
    ]);
    bundles.set(key, [...(bundles.get(key) ?? []), group]);
  }
  return [...bundles.values()].map((members) => {
    const first = members[0];
    return {
      id: first.id,
      ids: members.map((member) => member.id),
      activityName: first.activityName,
      instructorName: first.instructorName,
      capacity: first.capacity,
      status: first.status,
      instructions: first.instructions,
      rejectionReason: first.rejectionReason,
      schedules: [...members].sort(
        (a, b) => mondayFirst(a.startsAt[0]) - mondayFirst(b.startsAt[0]),
      ),
    };
  });
}

/** 0 for Monday ... 6 for Sunday (in UTC: close enough to order the days of a week). */
function mondayFirst(date: Date): number {
  return (date.getUTCDay() + 6) % 7;
}
