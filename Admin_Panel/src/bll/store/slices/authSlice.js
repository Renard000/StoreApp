import { createAsyncThunk, createSlice } from '@reduxjs/toolkit';

export const signIn = createAsyncThunk('auth/signIn', ({ email, password }, { extra }) =>
  extra.auth.signIn(email, password));

export const signOut = createAsyncThunk('auth/signOut', (_arg, { extra }) => {
  extra.auth.signOut();
});

export const authInitialState = { user: null, status: 'idle', error: null };

const authSlice = createSlice({
  name: 'auth',
  initialState: authInitialState,
  reducers: {
    sessionExpired(state) {
      state.user = null;
      state.status = 'idle';
      state.error = 'Votre session a expiré. Reconnectez-vous.';
    },
    clearError(state) {
      state.error = null;
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(signIn.pending, (state) => {
        state.status = 'loading';
        state.error = null;
      })
      .addCase(signIn.fulfilled, (state, { payload }) => {
        state.status = 'idle';
        state.user = payload;
      })
      .addCase(signIn.rejected, (state, action) => {
        state.status = 'idle';
        state.error = action.error.message;
      })
      .addCase(signOut.fulfilled, (state) => {
        state.user = null;
        state.error = null;
      });
  },
});

export const authReducer = authSlice.reducer;
export const authActions = authSlice.actions;

export const selectCurrentUser = (root) => root.auth.user;
export const selectAuthStatus = (root) => root.auth.status;
export const selectAuthError = (root) => root.auth.error;
