// Firestore security rules tests. Run with `npm test` from this folder: it starts the
// Firestore emulator, runs these tests against ../firestore.rules, and stops it.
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
      fromUid: 'bob', toUid: 'alice', amountPaise: 1000, createdBy: 'bob', createdAt: Timestamp.now(),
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

  test('the person who added an expense can edit it', async () => {
    await assertSucceeds(updateDoc(exp('bob', 'e-bob'), { title: 'Lunch', updatedAt: serverTimestamp() }));
  });

  test('edits may still include someone who has left', async () => {
    await assertSucceeds(updateDoc(exp('bob', 'e-bob'), { shares: { bob: 45000, dan: 45000 }, updatedAt: serverTimestamp() }));
  });

  test('another member cannot edit or delete it', async () => {
    await assertFails(updateDoc(exp('bob', 'e-alice'), { title: 'Mine', updatedAt: serverTimestamp() }));
    await assertFails(deleteDoc(exp('bob', 'e-alice')));
  });

  test('the group creator can edit and delete anyone’s expense', async () => {
    await assertSucceeds(updateDoc(exp('alice', 'e-bob'), { title: 'Fixed', updatedAt: serverTimestamp() }));
    await assertSucceeds(deleteDoc(exp('alice', 'e-bob')));
  });

  test('edits cannot change who created it', async () => {
    await assertFails(updateDoc(exp('bob', 'e-bob'), { createdBy: 'alice', updatedAt: serverTimestamp() }));
  });

  test('the creator can delete their own expense', async () => {
    await assertSucceeds(deleteDoc(exp('bob', 'e-bob')));
  });
});

// ---------------------------------------------------------------- settlements

describe('settlements', () => {
  const st = (uid, id = 'new') => doc(db(uid), 'groups', GID, 'settlements', id);
  const data = (by, overrides = {}) => ({
    fromUid: 'bob', toUid: 'alice', amountPaise: 30000, createdBy: by, createdAt: serverTimestamp(), ...overrides,
  });

  test('either person in the payment can record it', async () => {
    await assertSucceeds(setDoc(st('bob'), data('bob')));
    await assertSucceeds(setDoc(st('alice', 'n2'), data('alice')));
  });

  test('invalid settlements are refused', async () => {
    await assertFails(setDoc(st('bob'), data('bob', { toUid: 'bob' })));
    await assertFails(setDoc(st('bob'), data('bob', { amountPaise: 0 })));
    await assertFails(setDoc(st('bob'), data('bob', { toUid: 'carol' })));
    await assertFails(setDoc(st('bob'), data('alice')));
    await assertFails(setDoc(st('carol'), data('carol', { fromUid: 'carol' })));
  });

  test('settlements cannot be edited', async () => {
    await assertFails(updateDoc(st('bob', 's-bob'), { amountPaise: 1 }));
  });

  test('the recorder or group creator can delete one', async () => {
    await assertFails(deleteDoc(st('carol', 's-bob')));
    await assertSucceeds(deleteDoc(st('alice', 's-bob')));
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
    await assertSucceeds(b.commit());
  });

  test('a member cannot bulk delete', async () => {
    const fs = db('bob');
    const b = writeBatch(fs);
    b.delete(doc(fs, 'groups', GID, 'expenses', 'e-alice'));
    b.delete(doc(fs, 'groups', GID, 'expenses', 'e-bob'));
    await assertFails(b.commit());
  });
});
