import { Component } from 'react';

/**
 * Seul composant classe de l'application : les « limites d'erreur » n'existent qu'en classe.
 * Cycle de vie utilisé :
 * - getDerivedStateFromError : passe en mode erreur pendant le rendu ;
 * - componentDidCatch        : journalise l'erreur ;
 * - componentDidUpdate       : se réinitialise quand on change de page (resetKey).
 */
export class ErrorBoundary extends Component {
  state = { error: null };

  static getDerivedStateFromError(error) {
    return { error };
  }

  componentDidCatch(error, info) {
    console.error("Erreur d'affichage :", error, info.componentStack);
  }

  componentDidUpdate(prevProps) {
    if (this.state.error && prevProps.resetKey !== this.props.resetKey) {
      this.setState({ error: null });
    }
  }

  handleRetry = () => this.setState({ error: null });

  render() {
    if (!this.state.error) return this.props.children;
    return (
      <div className="state-block" role="alert">
        <span className="state-block__icon tone-danger"><i className="fa-solid fa-triangle-exclamation" aria-hidden="true" /></span>
        <h2 className="h5 mt-3">Cette page a rencontré un problème</h2>
        <p className="text-body-secondary">Réessayez. Si le problème continue, rechargez la page.</p>
        <button type="button" className="btn btn-primary" onClick={this.handleRetry}>Réessayer</button>
      </div>
    );
  }
}
