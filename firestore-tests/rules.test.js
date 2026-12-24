// Firestore security rules tests. Run with `npm test` from this folder: it starts the
// Firestore emulator, runs these tests against ../firestore.rules, and stops it.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { after, before, beforeEach, describe, test } from 'node:test';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  Timestamp,
  arrayRemove,
  arrayUnion,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

const PROJECT = 'demo-xpensesplitter';
const CODE = 'ABCD2345';
const GID = 'g1';

let env;

const db = (uid) => (uid ? env.authenticatedContext(uid).firestore() : env.unauthenticatedContext().firestore());

const member = (name, extra = {}) => ({ name, photoUrl: null, upiId: null, ...extra });

function expenseData(createdBy, overrides = {}) {
  return {
    title: 'Dinner',
    amountPaise: 90000,
    paidBy: { [createdBy]: 90000 },
    shares: { alice: 45000, bob: 45000 },
    splitType: 'EQUAL',
    category: 'food',
    note: null,
    date: Timestamp.fromDate(new Date('2026-12-01T12:00:00Z')),
    createdBy,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

// The fields the activity log snapshots, as the rules' snap() builds them.
function snap(d) {
  return {
    title: d.title, amountPaise: d.amountPaise, paidBy: d.paidBy, shares: d.shares,
    splitType: d.splitType, category: d.category ?? null, note: d.note ?? null, date: d.date,
  };
}

const seeded = (by) => expenseData(by);

// One logged edit: the expense update and its activity entry in one batch.
function editBatch(uid, id, before, changes, { editCount = 1, activity = {} } = {}) {
  const fs = db(uid);
  const b = writeBatch(fs);
  b.update(doc(fs, 'groups', GID, 'expenses', id), { ...changes, editCount, updatedAt: serverTimestamp() });
  b.set(doc(fs, 'groups', GID, 'activity', `${id}_e${editCount}`), {
    type: 'edit', expenseId: id, by: uid, at: serverTimestamp(),
    before: snap(before), after: snap({ ...before, ...changes }), ...activity,
  });
  return b;
}

function deleteBatch(uid, id, before, activity = {}) {
  const fs = db(uid);
  const b = writeBatch(fs);
  b.delete(doc(fs, 'groups', GID, 'expenses', id));
  b.set(doc(fs, 'groups', GID, 'activity', `${id}_del`), {
    type: 'delete', expenseId: id, by: uid, at: serverTimestamp(), before: snap(before), ...activity,
  });
  return b;
}

async function seed() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const fs = ctx.firestore();
    await setDoc(doc(fs, 'groups', GID), {
      name: 'Goa trip',
      createdBy: 'alice',
      memberIds: ['alice', 'bob'],
      members: { alice: member('Alice'), bob: member('Bob', { joinedVia: CODE }), dan: member('Dan (left)') },
      inviteCode: CODE,
      createdAt: Timestamp.now(),
      schemaVersion: 2,
    });
    await setDoc(doc(fs, 'invites', CODE), { groupId: GID, groupName: 'Goa trip', createdBy: 'alice' });
    await setDoc(doc(fs, 'groups', GID, 'expenses', 'e-alice'), {
      ...expenseData('alice'),
      createdAt: Timestamp.now(),
      updatedAt: Timestamp.now(),
    });
    await setDoc(doc(fs, 'groups', GID, 'expenses', 'e-bob'), {
      ...expenseData('bob'),
      createdAt: Timestamp.now(),
      updatedAt: Timestamp.now(),
    });
    await setDoc(doc(fs, 'groups', GID, 'settlements', 's-bob'), {
      fromUid: 'bob', toUid: 'alice', amountPaise: 1000, createdBy: 'bob', createdAt: Timestamp.now(), status: 'confirmed',
    });
    await setDoc(doc(fs, 'groups', GID, 'settlements', 's-pending'), {
      fromUid: 'bob', toUid: 'alice', amountPaise: 5000, createdBy: 'bob', createdAt: Timestamp.now(), status: 'pending',
    });
    // Old app format: emails as members, doc ID as code.
    await setDoc(doc(fs, 'groups', 'legacy'), {
      name: 'Old flat', createdBy: 'alice@example.com', members: ['alice@example.com'], createdAt: 1700000000000,
    });
    await setDoc(doc(fs, 'groups', 'legacy', 'expenses', 'x'), { title: 'Old', amount: 12.5, addedBy: 'Alice' });
    await setDoc(doc(fs, 'users', 'alice'), { name: 'Alice', email: 'alice@example.com', photoUrl: null, upiId: null });
  });
}

before(async () => {
  env = await initializeTestEnvironment({
    projectId: PROJECT,
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8'), host: '127.0.0.1', port: 8080 },
  });
});

beforeEach(async () => {
  await env.clearFirestore();
  await seed();
});

after(async () => {
  await env?.cleanup();
});

// ---------------------------------------------------------------- users

describe('users', () => {
  test('a user can read and write their own profile', async () => {
    await assertSucceeds(getDoc(doc(db('alice'), 'users', 'alice')));
    await assertSucceeds(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', email: 'b@x.in', photoUrl: null, upiId: 'bob@okaxis' }));
  });

  test('nobody else can read a profile', async () => {
    await assertFails(getDoc(doc(db('bob'), 'users', 'alice')));
    await assertFails(getDoc(doc(db(null), 'users', 'alice')));
  });

  test('profile fields are validated', async () => {
    await assertFails(setDoc(doc(db('bob'), 'users', 'bob'), { name: '', email: 'b@x.in' }));
    await assertFails(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', upiId: 'not a upi id' }));
    await assertFails(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', isAdmin: true }));
    await assertFails(setDoc(doc(db('bob'), 'users', 'alice'), { name: 'Mallory' }));
  });

  test('an avatar must be one of the known colours', async () => {
    await assertSucceeds(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', avatar: 'RANI' }));
    await assertSucceeds(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', avatar: null }));
    await assertFails(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', avatar: 'PURPLE' }));
    await assertFails(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', avatar: 'RANI:FLOWER' }));
    await assertFails(setDoc(doc(db('bob'), 'users', 'bob'), { name: 'Bob', avatar: 'https://example.com/me.png' }));
  });
});

// ---------------------------------------------------------------- invites

describe('invites', () => {
  test('a signed-in user can get an invite by code', async () => {
    const snap = await assertSucceeds(getDoc(doc(db('carol'), 'invites', CODE)));
    if (snap.data().groupName !== 'Goa trip') throw new Error('preview name missing');
  });

  test('signed-out users cannot get invites', async () => {
    await assertFails(getDoc(doc(db(null), 'invites', CODE)));
  });

  test('nobody can list invites', async () => {
    await assertFails(getDocs(collection(db('carol'), 'invites')));
    await assertFails(getDocs(collection(db('alice'), 'invites')));
  });

  test('an invite cannot point at someone else’s group', async () => {
    await assertFails(setDoc(doc(db('carol'), 'invites', 'ZZZZ2345'), { groupId: GID, groupName: 'Hijack', createdBy: 'carol' }));
  });

  test('a member can update only the preview name', async () => {
    await assertSucceeds(updateDoc(doc(db('bob'), 'invites', CODE), { groupName: 'Goa 2026' }));
    await assertFails(updateDoc(doc(db('bob'), 'invites', CODE), { groupId: 'other' }));
    await assertFails(updateDoc(doc(db('carol'), 'invites', CODE), { groupName: 'Nope' }));
  });

  test('only the creator can delete an invite', async () => {
    await assertFails(deleteDoc(doc(db('bob'), 'invites', CODE)));
    await assertSucceeds(deleteDoc(doc(db('alice'), 'invites', CODE)));
  });
});

// ---------------------------------------------------------------- groups

function newGroupBatch(fs, uid, { gid = 'g2', code = 'QRST6789', groupOverrides = {}, inviteOverrides = {}, skipInvite = false } = {}) {
  const b = writeBatch(fs);
  b.set(doc(fs, 'groups', gid), {
    name: 'Flat 4B',
    createdBy: uid,
    memberIds: [uid],
    members: { [uid]: member('Carol') },
    inviteCode: code,
    createdAt: serverTimestamp(),
    schemaVersion: 2,
    ...groupOverrides,
  });
  if (!skipInvite) b.set(doc(fs, 'invites', code), { groupId: gid, groupName: 'Flat 4B', createdBy: uid, ...inviteOverrides });
  return b;
}

describe('creating groups', () => {
  test('a user can create a group with its invite in one batch', async () => {
    await assertSucceeds(newGroupBatch(db('carol'), 'carol').commit());
  });

  test('the group must come with a matching invite', async () => {
    await assertFails(newGroupBatch(db('carol'), 'carol', { skipInvite: true }).commit());
  });

  test('the creator must be the only member and the caller', async () => {
    await assertFails(newGroupBatch(db('carol'), 'carol', { groupOverrides: { memberIds: ['carol', 'alice'] } }).commit());
    await assertFails(newGroupBatch(db('carol'), 'carol', { groupOverrides: { createdBy: 'alice' } }).commit());
    await assertFails(newGroupBatch(db('carol'), 'carol', { groupOverrides: { schemaVersion: 1 } }).commit());
  });

  test('invite codes avoid lookalike characters', async () => {
    await assertFails(newGroupBatch(db('carol'), 'carol', { code: 'ABCD0O1I' }).commit());
  });
});

describe('reading groups', () => {
  test('members can read their group', async () => {
    await assertSucceeds(getDoc(doc(db('bob'), 'groups', GID)));
  });

  test('non-members and signed-out users cannot', async () => {
    await assertFails(getDoc(doc(db('carol'), 'groups', GID)));
    await assertFails(getDoc(doc(db(null), 'groups', GID)));
  });

  test('a user can list the groups they belong to', async () => {
    const snap = await assertSucceeds(getDocs(query(collection(db('bob'), 'groups'), where('memberIds', 'array-contains', 'bob'))));
    if (snap.size !== 1) throw new Error(`expected 1 group, got ${snap.size}`);
  });

  test('nobody can list all groups or someone else’s groups', async () => {
    await assertFails(getDocs(collection(db('bob'), 'groups')));
    await assertFails(getDocs(query(collection(db('carol'), 'groups'), where('memberIds', 'array-contains', 'bob'))));
  });

  test('old email-based groups are not readable by anyone', async () => {
    await assertFails(getDoc(doc(db('alice'), 'groups', 'legacy')));
    await assertFails(getDocs(collection(db('alice'), 'groups', 'legacy', 'expenses')));
    await assertFails(getDocs(query(collection(db('alice'), 'groups'), where('members', 'array-contains', 'alice@example.com'))));
  });

  test('old groups cannot be joined or changed', async () => {
    await assertFails(updateDoc(doc(db('carol'), 'groups', 'legacy'), { members: arrayUnion('carol@example.com') }));
    await assertFails(deleteDoc(doc(db('alice'), 'groups', 'legacy')));
  });
});

describe('joining', () => {
  const join = (uid, entry = member('Carol', { joinedVia: CODE })) =>
    updateDoc(doc(db(uid), 'groups', GID), { memberIds: arrayUnion(uid), [`members.${uid}`]: entry });

  test('a non-member can join with the current invite code', async () => {
    await assertSucceeds(join('carol'));
    await assertSucceeds(getDoc(doc(db('carol'), 'groups', GID)));
  });

  test('two people joining at once both end up as members', async () => {
    await Promise.all([join('carol'), join('erin', member('Erin', { joinedVia: CODE }))]);
    const snap = await getDoc(doc(db('alice'), 'groups', GID));
    const ids = snap.data().memberIds.sort();
    if (ids.join() !== 'alice,bob,carol,erin') throw new Error(`lost a join: ${ids}`);
  });

  test('a wrong or missing code is refused', async () => {
    await assertFails(join('carol', member('Carol', { joinedVia: 'WXYZ2345' })));
    await assertFails(join('carol', member('Carol')));
  });

  test('a join fails once the invite is gone', async () => {
    await env.withSecurityRulesDisabled((ctx) => deleteDoc(doc(ctx.firestore(), 'invites', CODE)));
    await assertFails(join('carol'));
  });

  test('a joiner cannot add someone else or change anything else', async () => {
    await assertFails(updateDoc(doc(db('carol'), 'groups', GID), {
      memberIds: arrayUnion('carol', 'mallory'), 'members.carol': member('Carol', { joinedVia: CODE }),
    }));
    await assertFails(updateDoc(doc(db('carol'), 'groups', GID), {
      memberIds: arrayUnion('mallory'), 'members.mallory': member('Mallory', { joinedVia: CODE }),
    }));
    await assertFails(updateDoc(doc(db('carol'), 'groups', GID), {
      memberIds: arrayUnion('carol'), 'members.carol': member('Carol', { joinedVia: CODE }), name: 'Mine now',
    }));
    await assertFails(updateDoc(doc(db('carol'), 'groups', GID), {
      memberIds: arrayUnion('carol'), 'members.carol': member('Carol', { joinedVia: CODE }), 'members.bob': member('Bobby'),
    }));
  });

  test('someone who left can rejoin with the code', async () => {
    await assertSucceeds(updateDoc(doc(db('dan'), 'groups', GID), {
      memberIds: arrayUnion('dan'), 'members.dan': member('Dan', { joinedVia: CODE }),
    }));
  });
});

describe('changing groups', () => {
  test('a member can rename the group', async () => {
    await assertSucceeds(updateDoc(doc(db('bob'), 'groups', GID), { name: 'Goa 2026' }));
  });

  test('group names are validated', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { name: '' }));
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { name: 'x'.repeat(61) }));
  });

  test('a non-member cannot rename', async () => {
    await assertFails(updateDoc(doc(db('carol'), 'groups', GID), { name: 'Hacked' }));
  });

  test('a member can update their own entry but not someone else’s', async () => {
    await assertSucceeds(updateDoc(doc(db('bob'), 'groups', GID), { 'members.bob.name': 'Bobby', 'members.bob.upiId': 'bobby@okicici' }));
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { 'members.alice.name': 'Al' }));
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { 'members.bob.joinedVia': 'WXYZ2345' }));
    await assertSucceeds(updateDoc(doc(db('bob'), 'groups', GID), { 'members.bob.avatar': 'SKY' }));
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { 'members.bob.avatar': 'UNICORN' }));
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { 'members.alice.avatar': 'SKY' }));
  });

  test('createdBy, inviteCode and schemaVersion cannot be changed', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { createdBy: 'bob' }));
    await assertFails(updateDoc(doc(db('alice'), 'groups', GID), { inviteCode: 'WXYZ2345' }));
    await assertFails(updateDoc(doc(db('alice'), 'groups', GID), { schemaVersion: 3 }));
  });

  test('a member can leave and keeps their name in the members map', async () => {
    await assertSucceeds(updateDoc(doc(db('bob'), 'groups', GID), { memberIds: arrayRemove('bob') }));
    let data;
    await env.withSecurityRulesDisabled(async (ctx) => { data = (await getDoc(doc(ctx.firestore(), 'groups', GID))).data(); });
    if (!data.members.bob) throw new Error('name was dropped');
    if (data.memberIds.includes('bob')) throw new Error('still a member');
  });

  test('a member cannot remove someone else', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { memberIds: arrayRemove('alice') }));
  });

  test('the creator cannot leave but can remove others', async () => {
    await assertFails(updateDoc(doc(db('alice'), 'groups', GID), { memberIds: arrayRemove('alice') }));
    await assertSucceeds(updateDoc(doc(db('alice'), 'groups', GID), { memberIds: arrayRemove('bob') }));
  });

  test('only the creator can delete the group', async () => {
    await assertFails(deleteDoc(doc(db('bob'), 'groups', GID)));
    await assertSucceeds(deleteDoc(doc(db('alice'), 'groups', GID)));
  });
});

// ---------------------------------------------------------------- expenses

describe('expenses', () => {
  const exp = (uid, id = 'new') => doc(db(uid), 'groups', GID, 'expenses', id);

  test('members can read expenses, others cannot', async () => {
    await assertSucceeds(getDocs(collection(db('bob'), 'groups', GID, 'expenses')));
    await assertFails(getDocs(collection(db('carol'), 'groups', GID, 'expenses')));
    await assertFails(getDoc(doc(db('carol'), 'groups', GID, 'expenses', 'e-alice')));
  });

  test('a member can add a valid expense', async () => {
    await assertSucceeds(setDoc(exp('bob'), expenseData('bob')));
  });

  test('a non-member cannot add an expense', async () => {
    await assertFails(setDoc(exp('carol'), expenseData('carol', { paidBy: { alice: 90000 } })));
  });

  test('createdBy must be the caller and timestamps must be server time', async () => {
    await assertFails(setDoc(exp('bob'), expenseData('alice')));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { createdAt: Timestamp.now() })));
  });

  test('amounts must be positive whole paise', async () => {
    await assertFails(setDoc(exp('bob'), expenseData('bob', { amountPaise: 0 })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { amountPaise: -500 })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { amountPaise: 900.5 })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { amountPaise: '900' })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { amountPaise: 100000000001 })));
  });

  test('every UID in a new expense must be a current member', async () => {
    await assertFails(setDoc(exp('bob'), expenseData('bob', { shares: { bob: 45000, carol: 45000 } })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { paidBy: { carol: 90000 } })));
    // dan has left; new expenses cannot include him
    await assertFails(setDoc(exp('bob'), expenseData('bob', { shares: { bob: 45000, dan: 45000 } })));
  });

  test('field types and unknown fields are rejected', async () => {
    await assertFails(setDoc(exp('bob'), expenseData('bob', { splitType: 'MAGIC' })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { title: '' })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { date: '2026-12-01' })));
    await assertFails(setDoc(exp('bob'), expenseData('bob', { extra: true })));
  });

  test('the person who added an expense can edit it, with the edit logged', async () => {
    await assertSucceeds(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }).commit());
    const log = await getDoc(doc(db('alice'), 'groups', GID, 'activity', 'e-bob_e1'));
    assert.equal(log.data().before.title, 'Dinner');
    assert.equal(log.data().after.title, 'Lunch');
  });

  test('an edit without its activity entry is refused', async () => {
    await assertFails(updateDoc(exp('bob', 'e-bob'), { title: 'Lunch', editCount: 1, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(exp('bob', 'e-bob'), { title: 'Lunch', updatedAt: serverTimestamp() }));
  });

  test('the logged before and after must match the real expense', async () => {
    // Claims the amount used to be smaller than it was.
    await assertFails(editBatch('bob', 'e-bob', { ...seeded('bob'), amountPaise: 100 }, { title: 'Lunch' }).commit());
    // Claims a different result from what was written.
    await assertFails(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }, {
      activity: { after: snap({ ...seeded('bob'), title: 'Something else' }) },
    }).commit());
    // Logs it as someone else.
    await assertFails(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }, { activity: { by: 'alice' } }).commit());
  });

  test('edits are numbered one after another', async () => {
    await assertFails(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }, { editCount: 2 }).commit());
    await assertSucceeds(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }).commit());
    await assertSucceeds(editBatch('bob', 'e-bob', { ...seeded('bob'), title: 'Lunch' }, { amountPaise: 80000, paidBy: { bob: 80000 }, shares: { alice: 40000, bob: 40000 } }, { editCount: 2 }).commit());
  });

  test('edits may still include someone who has left', async () => {
    await assertSucceeds(editBatch('bob', 'e-bob', seeded('bob'), { shares: { bob: 45000, dan: 45000 } }).commit());
  });

  test('another member cannot edit or delete it', async () => {
    await assertFails(editBatch('bob', 'e-alice', seeded('alice'), { title: 'Mine' }).commit());
    await assertFails(deleteBatch('bob', 'e-alice', seeded('alice')).commit());
  });

  test('the group creator can edit and delete anyone’s expense, logged', async () => {
    await assertSucceeds(editBatch('alice', 'e-bob', seeded('bob'), { title: 'Fixed' }).commit());
    await assertSucceeds(deleteBatch('alice', 'e-bob', { ...seeded('bob'), title: 'Fixed' }).commit());
  });

  test('edits cannot change who created it', async () => {
    await assertFails(editBatch('bob', 'e-bob', seeded('bob'), { createdBy: 'alice' }).commit());
  });

  test('a delete must be logged with what was deleted', async () => {
    await assertFails(deleteDoc(exp('bob', 'e-bob')));
    await assertFails(deleteBatch('bob', 'e-bob', { ...seeded('bob'), amountPaise: 1 }).commit());
    await assertSucceeds(deleteBatch('bob', 'e-bob', seeded('bob')).commit());
  });

  test('new expenses start at edit zero', async () => {
    await assertFails(setDoc(exp('bob'), expenseData('bob', { editCount: 3 })));
    await assertSucceeds(setDoc(exp('bob'), expenseData('bob', { editCount: 0 })));
  });
});

// ---------------------------------------------------------------- activity

describe('activity log', () => {
  const act = (uid, id) => doc(db(uid), 'groups', GID, 'activity', id);

  test('entries cannot be made up without the matching change', async () => {
    await assertFails(setDoc(act('bob', 'e-bob_e1'), {
      type: 'edit', expenseId: 'e-bob', by: 'bob', at: serverTimestamp(), before: snap(seeded('bob')), after: snap(seeded('bob')),
    }));
    await assertFails(setDoc(act('bob', 'e-bob_del'), {
      type: 'delete', expenseId: 'e-bob', by: 'bob', at: serverTimestamp(), before: snap(seeded('bob')),
    }));
  });

  test('members can read the log, others cannot', async () => {
    await assertSucceeds(getDocs(collection(db('bob'), 'groups', GID, 'activity')));
    await assertFails(getDocs(collection(db('carol'), 'groups', GID, 'activity')));
  });

  test('entries cannot be changed or removed, even by the group creator', async () => {
    await assertSucceeds(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }).commit());
    await assertFails(updateDoc(act('alice', 'e-bob_e1'), { by: 'alice' }));
    await assertFails(deleteDoc(act('alice', 'e-bob_e1')));
    await assertFails(deleteDoc(act('bob', 'e-bob_e1')));
  });
});

// ---------------------------------------------------------------- settlements

describe('settlements', () => {
  const st = (uid, id = 'new') => doc(db(uid), 'groups', GID, 'settlements', id);
  const data = (by, overrides = {}) => ({
    fromUid: 'bob', toUid: 'alice', amountPaise: 30000, createdBy: by, createdAt: serverTimestamp(),
    status: by === 'bob' ? 'pending' : 'confirmed', ...overrides,
  });

  test('the payer records a pending payment; the receiver records a confirmed one', async () => {
    await assertSucceeds(setDoc(st('bob'), data('bob')));
    await assertSucceeds(setDoc(st('alice', 'n2'), data('alice')));
  });

  test('the payer cannot mark their own payment as confirmed', async () => {
    await assertFails(setDoc(st('bob'), data('bob', { status: 'confirmed' })));
    const { status, ...noStatus } = data('bob');
    await assertFails(setDoc(st('bob'), noStatus));
    await assertFails(setDoc(st('alice'), data('alice', { status: 'pending' })));
  });

  test('invalid settlements are refused', async () => {
    await assertFails(setDoc(st('bob'), data('bob', { toUid: 'bob' })));
    await assertFails(setDoc(st('bob'), data('bob', { amountPaise: 0 })));
    await assertFails(setDoc(st('bob'), data('bob', { toUid: 'carol' })));
    await assertFails(setDoc(st('bob'), data('alice', { status: 'pending' })));
    await assertFails(setDoc(st('carol'), data('carol', { fromUid: 'carol', status: 'pending' })));
  });

  test('only the receiver can confirm or decline a pending payment', async () => {
    await assertFails(updateDoc(st('bob', 's-pending'), { status: 'confirmed', respondedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(st('alice', 's-pending'), { status: 'confirmed', respondedAt: serverTimestamp() }));
  });

  test('the receiver can decline, and an answer cannot be changed later', async () => {
    await assertSucceeds(updateDoc(st('alice', 's-pending'), { status: 'declined', respondedAt: serverTimestamp() }));
    await assertFails(updateDoc(st('alice', 's-pending'), { status: 'confirmed', respondedAt: serverTimestamp() }));
  });

  test('confirming cannot change the amount or anything else', async () => {
    await assertFails(updateDoc(st('alice', 's-pending'), { status: 'confirmed', amountPaise: 1, respondedAt: serverTimestamp() }));
    await assertFails(updateDoc(st('alice', 's-pending'), { status: 'confirmed', respondedAt: Timestamp.now() }));
    await assertFails(updateDoc(st('alice', 's-pending'), { status: 'maybe', respondedAt: serverTimestamp() }));
    await assertFails(updateDoc(st('alice', 's-bob'), { status: 'declined', respondedAt: serverTimestamp() }));
  });

  test('only the payer can remove a payment', async () => {
    await assertFails(deleteDoc(st('carol', 's-bob')));
    // alice is the receiver and the group creator: removing it would raise what bob owes
    await assertFails(deleteDoc(st('alice', 's-bob')));
    await assertSucceeds(deleteDoc(st('bob', 's-bob')));
  });

  test('non-members cannot read settlements', async () => {
    await assertFails(getDocs(collection(db('carol'), 'groups', GID, 'settlements')));
  });
});

// ---------------------------------------------------------------- deleting a group

describe('deleting a group in batches', () => {
  test('the creator can delete 450 expenses in one batch', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const fs = ctx.firestore();
      for (let start = 0; start < 450; start += 150) {
        const b = writeBatch(fs);
        for (let i = start; i < start + 150; i++) {
          b.set(doc(fs, 'groups', GID, 'expenses', `bulk${i}`), { ...expenseData('bob'), createdAt: Timestamp.now(), updatedAt: Timestamp.now() });
        }
        await b.commit();
      }
    });
    const fs = db('alice');
    const b = writeBatch(fs);
    for (let i = 0; i < 450; i++) b.delete(doc(fs, 'groups', GID, 'expenses', `bulk${i}`));
    // Without the deleting mark each delete would need its own log entry.
    await assertFails(b.commit());
    await assertSucceeds(updateDoc(doc(fs, 'groups', GID), { deleting: true }));
    const b2 = writeBatch(fs);
    for (let i = 0; i < 450; i++) b2.delete(doc(fs, 'groups', GID, 'expenses', `bulk${i}`));
    await assertSucceeds(b2.commit());
  });

  test('while deleting, the creator clears settlements and the activity log', async () => {
    await assertSucceeds(editBatch('bob', 'e-bob', seeded('bob'), { title: 'Lunch' }).commit());
    const fs = db('alice');
    await assertFails(deleteDoc(doc(fs, 'groups', GID, 'activity', 'e-bob_e1')));
    await assertSucceeds(updateDoc(doc(fs, 'groups', GID), { deleting: true }));
    await assertSucceeds(deleteDoc(doc(fs, 'groups', GID, 'activity', 'e-bob_e1')));
    await assertSucceeds(deleteDoc(doc(fs, 'groups', GID, 'settlements', 's-bob')));
  });

  test('only the creator can mark a group as deleting', async () => {
    await assertFails(updateDoc(doc(db('bob'), 'groups', GID), { deleting: true }));
  });

  test('a member cannot bulk delete', async () => {
    const fs = db('bob');
    const b = writeBatch(fs);
    b.delete(doc(fs, 'groups', GID, 'expenses', 'e-alice'));
    b.delete(doc(fs, 'groups', GID, 'expenses', 'e-bob'));
    await assertFails(b.commit());
  });
});

// ---------------------------------------------------------------- repeating expenses

function ruleData(createdBy, overrides = {}) {
  const { date, ...rest } = expenseData(createdBy);
  return {
    ...rest,
    repeat: 'MONTHLY',
    anchorDay: 1,
    nextDate: Timestamp.fromDate(new Date('2027-01-01T00:00:00Z')),
    ...overrides,
  };
}

describe('repeating expenses', () => {
  const rule = (uid, id = 'r1') => doc(db(uid), 'groups', GID, 'recurring', id);
  const exp = (uid, id) => doc(db(uid), 'groups', GID, 'expenses', id);
  const seedRule = (data = {}) => env.withSecurityRulesDisabled((ctx) =>
    setDoc(doc(ctx.firestore(), 'groups', GID, 'recurring', 'r1'), {
      ...ruleData('alice'), createdAt: Timestamp.now(), updatedAt: Timestamp.now(), ...data,
    }));

  test('a member sets one up in the same batch as the first expense', async () => {
    const fs = db('bob');
    const b = writeBatch(fs);
    b.set(doc(fs, 'groups', GID, 'expenses', 'first'), expenseData('bob', { recurringId: 'r1' }));
    b.set(doc(fs, 'groups', GID, 'recurring', 'r1'), ruleData('bob'));
    await assertSucceeds(b.commit());
  });

  test('an expense cannot name a repeat that does not exist', async () => {
    await assertFails(setDoc(exp('bob', 'stray'), expenseData('bob', { recurringId: 'nope' })));
  });

  test('members can read them, others cannot', async () => {
    await seedRule();
    await assertSucceeds(getDocs(collection(db('bob'), 'groups', GID, 'recurring')));
    await assertFails(getDocs(collection(db('carol'), 'groups', GID, 'recurring')));
  });

  test('a non-member cannot set one up, and createdBy must be the caller', async () => {
    await assertFails(setDoc(rule('carol'), ruleData('carol', { paidBy: { alice: 90000 } })));
    await assertFails(setDoc(rule('bob'), ruleData('alice')));
  });

  test('the fields are validated', async () => {
    await assertFails(setDoc(rule('bob'), ruleData('bob', { repeat: 'DAILY' })));
    await assertFails(setDoc(rule('bob'), ruleData('bob', { anchorDay: 32 })));
    await assertFails(setDoc(rule('bob'), ruleData('bob', { amountPaise: 0 })));
    await assertFails(setDoc(rule('bob'), ruleData('bob', { shares: { alice: 45000, carol: 45000 } })));
    await assertFails(setDoc(rule('bob'), ruleData('bob', { extra: true })));
  });

  test('any member can add a due copy and move the date forward', async () => {
    await seedRule();
    const fs = db('bob');
    const b = writeBatch(fs);
    b.set(doc(fs, 'groups', GID, 'expenses', 'r1_20270101'), expenseData('bob', { recurringId: 'r1', date: Timestamp.fromDate(new Date('2027-01-01T00:00:00Z')) }));
    b.update(doc(fs, 'groups', GID, 'recurring', 'r1'), { nextDate: Timestamp.fromDate(new Date('2027-02-01T00:00:00Z')), updatedAt: serverTimestamp() });
    await assertSucceeds(b.commit());
  });

  test('the date only moves forward, and nothing else can change', async () => {
    await seedRule();
    await assertFails(updateDoc(rule('bob'), { nextDate: Timestamp.fromDate(new Date('2026-12-01T00:00:00Z')), updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(rule('bob'), { amountPaise: 100, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(rule('carol'), { nextDate: Timestamp.fromDate(new Date('2027-02-01T00:00:00Z')), updatedAt: serverTimestamp() }));
  });

  test('an edit cannot attach or detach an expense from a repeat', async () => {
    await seedRule();
    const before = expenseData('alice');
    const b = editBatch('alice', 'e-alice', before, { recurringId: 'r1' });
    await assertFails(b.commit());
  });

  test('any member can stop it; then no more copies can be added', async () => {
    await seedRule();
    await assertFails(deleteDoc(rule('carol')));
    await assertSucceeds(deleteDoc(rule('bob')));
    await assertFails(setDoc(exp('alice', 'r1_20270101'), expenseData('alice', { recurringId: 'r1' })));
  });
});
