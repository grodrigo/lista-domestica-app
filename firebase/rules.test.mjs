// Prueba las reglas de acceso contra un Firestore simulado. Nunca toca el proyecto real.
import { readFileSync } from 'node:fs'
import { after, before, beforeEach, test } from 'node:test'
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import {
  Bytes, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, Timestamp, updateDoc, writeBatch,
} from 'firebase/firestore'

const CODE = 'ABCDEFGH23'
const sealed = (size = 60) => Bytes.fromUint8Array(new Uint8Array(size))
const pan = { name: sealed(), note: sealed(), needed: sealed() }
let env, ana, beto, extraño

const ref = (db, path) => doc(db, path)
const join = (db, uid, code) => setDoc(ref(db, `lists/L/members/${uid}`), { code })

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-reglas',
    firestore: { rules: readFileSync(new URL('./firestore.rules', import.meta.url), 'utf8'), host: '127.0.0.1', port: 8080 },
  })
})
after(() => env.cleanup())

beforeEach(async () => {
  await env.clearFirestore()
  ana = env.authenticatedContext('ana').firestore()
  beto = env.authenticatedContext('beto').firestore()
  extraño = env.authenticatedContext('x').firestore()
  const batch = writeBatch(ana)
  batch.set(ref(ana, 'lists/L'), { name: sealed() })
  batch.set(ref(ana, 'lists/L/members/ana'), {})
  await assertSucceeds(batch.commit())
  await assertSucceeds(setDoc(ref(ana, 'lists/L/items/pan'), pan))
  await assertSucceeds(setDoc(ref(ana, `invites/${CODE}`), { listId: 'L', createdAt: serverTimestamp() }))
})

test('sin invitación no se ve ni se cambia nada', async () => {
  const anonimo = env.unauthenticatedContext().firestore()
  for (const db of [extraño, anonimo]) {
    await assertFails(getDoc(ref(db, 'lists/L')))
    await assertFails(getDocs(collection(db, 'lists')))
    await assertFails(getDocs(collection(db, 'lists/L/items')))
    await assertFails(getDocs(collection(db, 'lists/L/members')))
    await assertFails(setDoc(ref(db, 'lists/L/items/x'), pan))
    await assertFails(deleteDoc(ref(db, 'lists/L')))
    await assertFails(getDocs(collection(db, 'invites')))
    await assertFails(setDoc(ref(db, 'invites/ZZZZZZZZ99'), { listId: 'L', createdAt: serverTimestamp() }))
  }
})

test('con el código se entra y se puede leer y cambiar', async () => {
  await assertSucceeds(getDoc(ref(beto, `invites/${CODE}`)))
  await assertSucceeds(join(beto, 'beto', CODE))
  await assertSucceeds(getDocs(collection(beto, 'lists/L/items')))
  await assertSucceeds(updateDoc(ref(beto, 'lists/L/items/pan'), { needed: sealed() }))
  await assertSucceeds(updateDoc(ref(beto, 'lists/L'), { name: sealed(92) }))
  await assertSucceeds(join(beto, 'beto', CODE))
})

test('no sirve un código inventado, de otra lista o vencido', async () => {
  await assertFails(join(beto, 'beto', 'INVENTADO2'))
  await assertFails(setDoc(ref(beto, 'lists/L/members/beto'), {}))
  await env.withSecurityRulesDisabled(async (admin) => {
    const db = admin.firestore()
    await setDoc(ref(db, 'invites/DEOTRA2345'), { listId: 'M', createdAt: Timestamp.now() })
    await setDoc(ref(db, 'invites/VENCIDA234'), { listId: 'L', createdAt: Timestamp.fromMillis(Date.now() - 49 * 3600e3) })
  })
  await assertFails(join(beto, 'beto', 'DEOTRA2345'))
  await assertFails(join(beto, 'beto', 'VENCIDA234'))
  await assertFails(getDoc(ref(beto, 'invites/VENCIDA234')))
})

test('nadie puede meter ni sacar a otra persona', async () => {
  await assertFails(join(beto, 'x', CODE))
  await assertSucceeds(join(beto, 'beto', CODE))
  await assertFails(deleteDoc(ref(beto, 'lists/L/members/ana')))
})

test('quien se va deja de ver la lista', async () => {
  await join(beto, 'beto', CODE)
  await assertSucceeds(deleteDoc(ref(beto, 'lists/L/members/beto')))
  await assertFails(getDocs(collection(beto, 'lists/L/items')))
})

test('la última persona puede borrar todo', async () => {
  await assertSucceeds(deleteDoc(ref(ana, 'lists/L/items/pan')))
  const batch = writeBatch(ana)
  batch.delete(ref(ana, 'lists/L'))
  batch.delete(ref(ana, 'lists/L/members/ana'))
  await assertSucceeds(batch.commit())
  await assertFails(join(beto, 'beto', CODE))
})

test('se rechazan datos con otra forma', async () => {
  await assertFails(setDoc(ref(ana, 'lists/L/items/a'), { ...pan, name: sealed(59) }))
  await assertFails(setDoc(ref(ana, 'lists/L/items/a'), { ...pan, name: sealed(1025) }))
  await assertFails(setDoc(ref(ana, 'lists/L/items/a'), { ...pan, otro: 1 }))
  await assertFails(setDoc(ref(ana, 'lists/L/items/a'), { name: sealed() }))
  // Nada sin cifrar, como mandaba la 0.5.
  await assertFails(setDoc(ref(ana, 'lists/L/items/a'), { name: 'Pan', note: '', needed: true }))
  await assertFails(updateDoc(ref(ana, 'lists/L'), { name: 'Súper' }))
  await assertFails(setDoc(ref(ana, 'invites/ABCDEFGH24'), { listId: 'L', createdAt: Timestamp.fromMillis(Date.now() + 9e8) }))
})
