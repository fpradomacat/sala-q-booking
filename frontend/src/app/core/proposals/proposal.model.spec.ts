import { groupProposals, Proposal } from './proposal.model';

const proposal = (id: string, seriesId: string | null, startsAt: string): Proposal => ({
  id,
  seriesId,
  activityName: 'Breathwork',
  instructorId: 'i1',
  instructorName: 'Clara Vidal',
  startsAt,
  endsAt: startsAt,
  capacity: 3,
  status: 'PENDING_APPROVAL',
  instructions: null,
  rejectionReason: null,
  repeats: 'WEEKLY',
  openEnded: true,
});

describe('groupProposals', () => {
  it('puts the sessions of a series together and keeps single sessions apart', () => {
    const groups = groupProposals([
      proposal('a', 's1', '2027-03-01T18:00:00Z'),
      proposal('b', null, '2027-03-02T18:00:00Z'),
      proposal('c', 's1', '2027-03-08T18:00:00Z'),
    ]);

    expect(groups.map((g) => [g.id, g.startsAt.length])).toEqual([
      ['a', 2],
      ['b', 1],
    ]);
  });
});
