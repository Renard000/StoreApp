import { createAsyncThunk, createEntityAdapter, createSlice } from '@reduxjs/toolkit';

const DEFAULT_TTL_MS = 60_000;
const cacheKeyOf = ({ force, ...params } = {}) => JSON.stringify(params);

/**
 * Fabrique (patron Factory) : crée un slice Redux CRUD complet pour une collection
 * (lire avec cache, créer, modifier, supprimer, états de chargement et d'erreur).
 * Ajouter une collection = un appel à cette fonction, sans la modifier (principe Ouvert/Fermé).
 *
 * @param {object} config
 * @param {string} config.name          clé du slice dans le store
 * @param {Function} config.fetchAll    (services, params, signal) => Promise<items[]>
 * @param {Function} [config.createOne] (services, values) => Promise<item>
 * @param {Function} [config.updateOne] (services, { id, values }) => Promise<item>
 * @param {Function} [config.removeOne] (services, id) => Promise<void>
 * @param {Function} [config.sortComparer]
 * @param {number} [config.ttlMs]       durée pendant laquelle les données sont considérées fraîches
 */
export function createCollectionSlice({
  name, fetchAll, createOne, updateOne, removeOne, sortComparer, ttlMs = DEFAULT_TTL_MS,
}) {
  // Données normalisées { ids, entities } : recherche par id en O(1), mises à jour ciblées.
  const adapter = createEntityAdapter({ sortComparer });

  const fetchThunk = createAsyncThunk(
    `${name}/fetchAll`,
    async (params = {}, { extra, signal }) => ({
      items: await fetchAll(extra, params, signal),
      key: cacheKeyOf(params),
      fetchedAt: Date.now(),
    }),
    {
      // Cache : pas de requête si les mêmes données sont déjà en cours de chargement ou encore fraîches.
      condition: (params = {}, { getState }) => {
        if (params.force) return true;
        const state = getState()[name];
        const key = cacheKeyOf(params);
        if (state.status === 'loading' && state.requestKey === key) return false;
        const fresh = state.loadedKey === key && Date.now() - state.fetchedAt < ttlMs;
        return !fresh;
      },
    },
  );

  const optional = (fn, type, payloadCreator) => (fn ? createAsyncThunk(`${name}/${type}`, payloadCreator) : null);
  const createThunk = optional(createOne, 'create', (values, { extra }) => createOne(extra, values));
  const updateThunk = optional(updateOne, 'update', (arg, { extra }) => updateOne(extra, arg));
  const removeThunk = optional(removeOne, 'remove', async (id, { extra }) => {
    await removeOne(extra, id);
    return id;
  });

  const slice = createSlice({
    name,
    initialState: adapter.getInitialState({
      status: 'idle', // idle | loading | succeeded | failed
      error: null,
      requestKey: null,
      loadedKey: null,
      fetchedAt: 0,
      saving: false,
      removingId: null,
    }),
    reducers: {},
    extraReducers: (builder) => {
      builder
        .addCase(fetchThunk.pending, (state, action) => {
          const key = cacheKeyOf(action.meta.arg);
          if (key !== state.loadedKey) adapter.removeAll(state); // autre filtre : on n'affiche pas l'ancien
          state.status = 'loading';
          state.error = null;
          state.requestKey = key;
        })
        .addCase(fetchThunk.fulfilled, (state, { payload }) => {
          if (payload.key !== state.requestKey) return; // réponse d'une ancienne requête : ignorée
          adapter.setAll(state, payload.items);
          state.status = 'succeeded';
          state.loadedKey = payload.key;
          state.fetchedAt = payload.fetchedAt;
        })
        .addCase(fetchThunk.rejected, (state, action) => {
          if (cacheKeyOf(action.meta.arg) !== state.requestKey) return;
          if (action.meta.aborted) {
            state.status = state.loadedKey === state.requestKey ? 'succeeded' : 'idle';
            return;
          }
          state.status = 'failed';
          state.error = action.error.message;
        });

      [createThunk, updateThunk].filter(Boolean).forEach((thunk) => {
        builder
          .addCase(thunk.pending, (state) => {
            state.saving = true;
          })
          .addCase(thunk.fulfilled, (state, { payload }) => {
            state.saving = false;
            adapter.upsertOne(state, payload); // ajout ou remplacement : seul cet élément change
          })
          .addCase(thunk.rejected, (state) => {
            state.saving = false;
          });
      });

      if (removeThunk) {
        builder
          .addCase(removeThunk.pending, (state, { meta }) => {
            state.removingId = meta.arg;
          })
          .addCase(removeThunk.fulfilled, (state, { payload }) => {
            state.removingId = null;
            adapter.removeOne(state, payload);
          })
          .addCase(removeThunk.rejected, (state) => {
            state.removingId = null;
          });
      }
    },
  });

  const selectSlice = (root) => root[name];
  return {
    reducer: slice.reducer,
    thunks: { fetchAll: fetchThunk, create: createThunk, update: updateThunk, remove: removeThunk },
    selectors: {
      ...adapter.getSelectors(selectSlice), // selectAll est mémoïsé : même tableau tant que rien ne change
      selectStatus: (root) => selectSlice(root).status,
      selectError: (root) => selectSlice(root).error,
      selectSaving: (root) => selectSlice(root).saving,
      selectRemovingId: (root) => selectSlice(root).removingId,
    },
  };
}
