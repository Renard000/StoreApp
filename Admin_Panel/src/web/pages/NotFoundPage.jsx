import { Link } from 'react-router-dom';
import { EmptyState } from '../components/States';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export default function NotFoundPage() {
  useDocumentTitle('Page introuvable');
  return (
    <div className="card">
      <EmptyState icon="fa-compass" title="Page introuvable" text="Cette adresse ne correspond à aucune page."
        action={<Link to="/" className="btn btn-primary btn-sm">Retour au tableau de bord</Link>} />
    </div>
  );
}
