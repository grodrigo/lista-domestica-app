// Prueba las reglas contra un Firestore simulado. Nunca toca un proyecto real.
import { readFileSync } from 'node:fs'
import { after, before, beforeEach, test } from 'node:test'
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import {
  arrayRemove, arrayUnion, collection, deleteDoc, deleteField, doc, getDoc, getDocs, serverTimestamp, setDoc,
  Timestamp, updateDoc, writeBatch,
} from 'firebase/firestore'

const CODE = 'a'.repeat(32), OTHER = 'b'.repeat(32)
const x = (size = 80) => 'A'.repeat(size)
const ref = (db, path) => doc(db, path)
const items = (count, size = 80) => Object.fromEntries(Array.from({ length: count }, (_, i) => [`i${i}`, x(size)]))
const list = (uid, count = 1) =>
  ({ name: x(), names: items(count), notes: items(count), needed: items(count), members: { [uid]: '' } })
const admin = (work) => env.withSecurityRulesDisabled((context) => work(context.firestore()))
const user = (uid) => env.authenticatedContext(uid).firestore()

function create(db, uid, id, data = list(uid)) {
  const batch = writeBatch(db)
  batch.set(ref(db, `lists/${id}`), data)
  batch.set(ref(db, `users/${uid}`), { lists: arrayUnion(id) }, { merge: true })
  return batch.commit()
}
function join(db, uid, id, code) {
  const batch = writeBatch(db)
  batch.update(ref(db, `lists/${id}`), { [`members.${uid}`]: code })
  batch.set(ref(db, `users/${uid}`), { lists: arrayUnion(id) }, { merge: true })
  return batch.commit()
}
function leave(db, uid, id) {
  const batch = writeBatch(db)
  batch.update(ref(db, `lists/${id}`), { [`members.${uid}`]: deleteField() })
  batch.update(ref(db, `users/${uid}`), { lists: arrayRemove(id) })
  return batch.commit()
}
const invitation = (listId) => ({ listId, key: x(148), createdAt: serverTimestamp() })
function invite(db, id, code = CODE, old) {
  const batch = writeBatch(db)
  batch.update(ref(db, `lists/${id}`), { invite: { id: code, words: x(), createdAt: serverTimestamp() } })
  batch.set(ref(db, `invites/${code}`), invitation(id))
  if (old) batch.delete(ref(db, `invites/${old}`))
  return batch.commit()
}

let env, ana, beto
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-reglas',
    firestore: { rules: readFileSync(new URL('./firestore.rules', import.meta.url), 'utf8'), host: '127.0.0.1', port: 8080 },
  })
})
after(() => env.cleanup())
beforeEach(async () => {
  await env.clearFirestore()
  ana = user('ana'); beto = user('beto')
  await assertSucceeds(create(ana, 'ana', 'L'))
  await assertSucceeds(invite(ana, 'L'))
})

test('sin invitación no se ve ni se cambia nada', async () => {
  for (const db of [beto, env.unauthenticatedContext().firestore()]) {
    await assertFails(getDoc(ref(db, 'lists/L')))
    await assertFails(getDocs(collection(db, 'lists')))
    await assertFails(updateDoc(ref(db, 'lists/L'), { name: x(90) }))
    await assertFails(updateDoc(ref(db, 'lists/L'), { name: x() })) // escribir lo mismo también gasta cupo
    await assertFails(updateDoc(ref(db, 'lists/L'), { 'members.beto': deleteField() }))
    await assertFails(deleteDoc(ref(db, 'lists/L')))
    await assertFails(getDoc(ref(db, 'users/ana')))
    await assertFails(setDoc(ref(db, 'users/ana'), { lists: [] }))
  }
})

test('con el código se entra y se puede leer y cambiar', async () => {
  await assertSucceeds(join(beto, 'beto', 'L', CODE))
  await assertSucceeds(getDoc(ref(beto, 'lists/L')))
  await assertSucceeds(updateDoc(ref(beto, 'lists/L'), { 'needed.i0': x(80) + '' }))
  await assertSucceeds(updateDoc(ref(beto, 'lists/L'), { 'names.i9': x(), 'notes.i9': x(), 'needed.i9': x() }))
  await assertSucceeds(updateDoc(ref(beto, 'lists/L'),
    { 'names.i0': deleteField(), 'notes.i0': deleteField(), 'needed.i0': deleteField() }))
  await assertSucceeds(join(beto, 'beto', 'L', CODE))
})

test('no sirve un código inventado, anterior o vencido', async () => {
  await assertFails(join(beto, 'beto', 'L', OTHER))
  await assertFails(join(beto, 'beto', 'L', ''))
  await assertFails(invite(ana, 'L', OTHER)) // sin borrar la anterior
  await assertSucceeds(invite(ana, 'L', OTHER, CODE))
  await assertFails(join(beto, 'beto', 'L', CODE))
  await admin((db) => updateDoc(ref(db, 'lists/L'),
    { invite: { id: CODE, words: x(), createdAt: Timestamp.fromMillis(Date.now() - 25 * 3600e3) } }))
  await admin((db) => setDoc(ref(db, `invites/${CODE}`),
    { listId: 'L', key: x(148), createdAt: Timestamp.fromMillis(Date.now() - 25 * 3600e3) }))
  await assertFails(join(beto, 'beto', 'L', CODE))
  await assertFails(getDoc(ref(beto, `invites/${CODE}`)))
  await assertSucceeds(create(ana, 'ana', 'SIN'))
  await assertFails(join(beto, 'beto', 'SIN', CODE))
  await assertFails(join(beto, 'beto', 'NOEXISTE', CODE))
})

test('las invitaciones se abren solo si se conocen, y no se pueden falsear', async () => {
  await assertSucceeds(getDoc(ref(beto, `invites/${CODE}`)))
  await assertFails(getDocs(collection(beto, 'invites')))
  await assertFails(getDoc(ref(beto, `invites/${OTHER}`)))
  await assertFails(getDoc(ref(env.unauthenticatedContext().firestore(), `invites/${CODE}`)))
  await assertFails(deleteDoc(ref(beto, `invites/${CODE}`)))
  await assertFails(setDoc(ref(beto, `invites/${OTHER}`), invitation('L')))
  await assertSucceeds(create(beto, 'beto', 'B'))
  await assertFails(invite(beto, 'B', CODE)) // apropiarse de una ajena
  await assertFails(setDoc(ref(ana, `invites/${OTHER}`), invitation('L'))) // una segunda, suelta
  await assertFails(invite(ana, 'L', 'corto', CODE))
  await assertSucceeds(invite(ana, 'L')) // renovar la misma
  const batch = writeBatch(ana)
  batch.update(ref(ana, 'lists/L'), { invite: deleteField() })
  await assertFails(batch.commit()) // quitarla sin borrarla
  const clean = writeBatch(ana)
  clean.update(ref(ana, 'lists/L'), { invite: deleteField() })
  clean.delete(ref(ana, `invites/${CODE}`))
  await assertSucceeds(clean.commit())
})

test('la 0.7 sigue sincronizando, aunque no pueda invitar', async () => {
  await admin((db) => updateDoc(ref(db, 'lists/L'), { invite: { code: 'ABCDEFGH23', createdAt: Timestamp.now() } }))
  await assertSucceeds(updateDoc(ref(ana, 'lists/L'), { name: x(90) }))
  await assertSucceeds(invite(ana, 'L', OTHER))
})

test('nadie puede meter ni sacar a otra persona, ni vaciar el grupo', async () => {
  await assertFails(updateDoc(ref(beto, 'lists/L'), { 'members.x': CODE }))
  await assertFails(updateDoc(ref(ana, 'lists/L'), { 'members.x': CODE }))
  await assertSucceeds(join(beto, 'beto', 'L', CODE))
  await assertFails(updateDoc(ref(beto, 'lists/L'), { 'members.ana': deleteField() }))
  await assertFails(deleteDoc(ref(beto, 'lists/L')))
})

test('quien se va deja de ver la lista, y la última persona la borra', async () => {
  await join(beto, 'beto', 'L', CODE)
  await assertSucceeds(leave(beto, 'beto', 'L'))
  await assertFails(getDoc(ref(beto, 'lists/L')))
  await assertFails(deleteDoc(ref(ana, 'lists/L'))) // dejando la invitación
  const batch = writeBatch(ana)
  batch.delete(ref(ana, 'lists/L'))
  batch.delete(ref(ana, `invites/${CODE}`))
  batch.update(ref(ana, 'users/ana'), { lists: arrayRemove('L') })
  await assertSucceeds(batch.commit())
})

test('hasta 10 personas por lista', async () => {
  for (let i = 2; i <= 10; i++) await assertSucceeds(join(user(`p${i}`), `p${i}`, 'L', CODE))
  await assertFails(join(beto, 'beto', 'L', CODE))
  await assertSucceeds(leave(user('p2'), 'p2', 'L'))
  await assertSucceeds(join(beto, 'beto', 'L', CODE))
})

test('hasta 10 listas por instalación, sin trampas para liberar lugar', async () => {
  for (let i = 2; i <= 10; i++) await assertSucceeds(create(ana, 'ana', `L${i}`))
  await assertFails(create(ana, 'ana', 'L11'))
  await assertFails(setDoc(ref(ana, 'lists/L11'), list('ana'))) // sin anotarla
  await assertFails(updateDoc(ref(ana, 'users/ana'), { lists: arrayRemove('L') })) // sigue adentro
  await assertFails(setDoc(ref(ana, 'users/ana'), { lists: [] }))
  await assertFails(deleteDoc(ref(ana, 'users/ana')))
  await assertSucceeds(join(beto, 'beto', 'L', CODE))
  await assertSucceeds(leave(ana, 'ana', 'L'))
  await assertSucceeds(create(ana, 'ana', 'L11'))
})

test('hasta 200 artículos, y el tope entra aunque sean largos', async () => {
  await assertSucceeds(create(beto, 'beto', 'B', list('beto', 200)))
  await assertFails(updateDoc(ref(beto, 'lists/B'), { 'names.y': x(), 'notes.y': x(), 'needed.y': x() }))
  await assertSucceeds(updateDoc(ref(beto, 'lists/B'), { names: items(200, 552), notes: items(200, 552) }))
  await assertFails(updateDoc(ref(beto, 'lists/B'), { names: items(200, 561) }))
  await assertFails(create(beto, 'beto', 'C', list('beto', 201)))
})

test('no se puede guardar otra cosa', async () => {
  const L = ref(ana, 'lists/L')
  await assertFails(updateDoc(L, { otro: x() }))
  await assertFails(updateDoc(L, { name: 'Súper' })) // sin cifrar
  await assertFails(updateDoc(L, { name: x(601) }))
  await assertFails(updateDoc(L, { 'needed.i0': true }))
  await assertFails(updateDoc(L, { 'names.i0': { a: x() } }))
  await assertFails(updateDoc(L, { 'names.i7': x() })) // artículo a medias
  await assertFails(updateDoc(L, { needed: items(1, 16001) }))
  await assertFails(updateDoc(L, { invite: { id: CODE, words: x(), createdAt: Timestamp.fromMillis(Date.now() + 9e8) } }))
  await assertFails(setDoc(ref(ana, 'lists/L/items/a'), { name: x() }))
  await assertFails(setDoc(ref(ana, 'fotos/a'), { name: x() }))
  await assertFails(setDoc(ref(ana, 'users/ana'), { lists: ['L'], otro: 1 }))
})
