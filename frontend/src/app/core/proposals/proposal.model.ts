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
