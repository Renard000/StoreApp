import { createAsyncThunk, createEntityAdapter, createSlice } from '@reduxjs/toolkit';
import { Product } from '../../../domain/Product';
import { validated } from '../validated';

export const PRODUCTS_PAGE_SIZE = 10;
const FRESH_MS = 30_000;

const adapter = createEntityAdapter();
const argsOf = ({ page = 1, q = '' } = {}) => ({ page, q: q.trim() });

export const fetchProducts = createAsyncThunk(
  'products/fetchPage',
  async (arg = {}, { extra, signal }) => {
    const { page, q } = argsOf(arg);
    const result = await extra.products.getPage({ page, q, limit: PRODUCTS_PAGE_SIZE }, signal);
    return { ...result, q, fetchedAt: Date.now() };
  },
  {
    condition: (arg = {}, { getState }) => {
      if (arg.force) return true;
      const state = getState().products;
      const { page, q } = argsOf(arg);
      const fresh = state.status === 'succeeded'
        && state.page === page
        && state.query === q
        && Date.now() - state.fetchedAt < FRESH_MS;
      return !fresh;
    },
  },
);

/** Valide (fichiers compris), envoie les nouvelles images, puis enregistre. */
const saveProduct = (extra, values, persist) => {
  validated(new Product(values));
  return extra.media.saveWithUploads(values, ['images'], (resolved) => persist(new Product(resolved)));
};

export const createProduct = createAsyncThunk('products/create', (values, { extra }) =>
  saveProduct(extra, values, (product) => extra.products.create(product)));

export const updateProduct = createAsyncThunk('products/update', ({ id, values }, { extra }) =>
  saveProduct(extra, values, (product) => extra.products.update(id, product)));

export const deleteProduct = createAsyncThunk('products/delete', async (id, { extra }) => {
  await extra.products.remove(id);
  return id;
});

export const toggleProductFlag = createAsyncThunk('products/toggleFlag', ({ id, flag, value }, { extra }) =>
  extra.products.updateFlags(id, { [flag]: value }));

const productsSlice = createSlice({
  name: 'products',
  initialState: adapter.getInitialState({
    status: 'idle',
    error: null,
    page: 1,
    pages: 1,
    total: 0,
    query: '',
    fetchedAt: 0,
    requestId: null,
    saving: false,
    removingId: null,
    revision: 0, // augmente à chaque ajout : les pages ouvertes savent qu'il faut recharger
  }),
  reducers: {},
  extraReducers: (builder) => {
    builder
      .addCase(fetchProducts.pending, (state, action) => {
        state.requestId = action.meta.requestId;
        state.status = 'loading';
        state.error = null;
      })
      .addCase(fetchProducts.fulfilled, (state, action) => {
        // Recherche tapée vite : seule la réponse de la dernière requête est gardée.
        if (action.meta.requestId !== state.requestId) return;
        const { items, page, pages, total, q, fetchedAt } = action.payload;
        adapter.setAll(state, items);
        Object.assign(state, { status: 'succeeded', page, pages, total, query: q, fetchedAt });
      })
      .addCase(fetchProducts.rejected, (state, action) => {
        if (action.meta.requestId !== state.requestId) return;
        if (action.meta.aborted) {
          state.status = state.fetchedAt ? 'succeeded' : 'idle';
          return;
        }
        state.status = 'failed';
        state.error = action.error.message;
      })

      .addCase(createProduct.pending, (state) => {
        state.saving = true;
      })
      .addCase(createProduct.fulfilled, (state) => {
        state.saving = false;
        state.total += 1;
        state.fetchedAt = 0; // la page affichée n'est plus à jour
        state.revision += 1;
      })
      .addCase(createProduct.rejected, (state) => {
        state.saving = false;
      })

      .addCase(updateProduct.pending, (state) => {
        state.saving = true;
      })
      .addCase(updateProduct.fulfilled, (state, { payload }) => {
        state.saving = false;
        adapter.upsertOne(state, payload);
      })
      .addCase(updateProduct.rejected, (state) => {
        state.saving = false;
      })

      .addCase(deleteProduct.pending, (state, { meta }) => {
        state.removingId = meta.arg;
      })
      .addCase(deleteProduct.fulfilled, (state, { payload }) => {
        state.removingId = null;
        adapter.removeOne(state, payload);
        state.total = Math.max(0, state.total - 1);
        state.fetchedAt = 0; // la page doit se compléter avec le produit suivant
        state.revision += 1;
      })
      .addCase(deleteProduct.rejected, (state) => {
        state.removingId = null;
      })

      // Mise à jour optimiste : l'interrupteur bouge tout de suite, on annule si le serveur refuse.
      .addCase(toggleProductFlag.pending, (state, { meta }) => {
        const product = state.entities[meta.arg.id];
        if (product) product[meta.arg.flag] = meta.arg.value;
      })
      .addCase(toggleProductFlag.rejected, (state, { meta }) => {
        const product = state.entities[meta.arg.id];
        if (product) product[meta.arg.flag] = !meta.arg.value;
      })
      .addCase(toggleProductFlag.fulfilled, (state, { payload }) => {
        if (state.entities[payload.id]) adapter.upsertOne(state, payload);
      });
  },
});

export const productsReducer = productsSlice.reducer;

const selectors = adapter.getSelectors((root) => root.products);
export const selectProducts = selectors.selectAll;
export const selectProductById = selectors.selectById;
export const selectProductsRemovingId = (root) => root.products.removingId;
export const selectProductsStatus = (root) => root.products.status;
export const selectProductsError = (root) => root.products.error;
export const selectProductsTotal = (root) => root.products.total;
export const selectProductsPages = (root) => root.products.pages;
export const selectProductsSaving = (root) => root.products.saving;
export const selectProductsRevision = (root) => root.products.revision;
