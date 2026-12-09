import { useMemo } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Category } from '../../../domain/Category';
import { categories } from '../../../bll/store/slices/catalogSlices';
import { FormActions, FormField } from '../../components/FormField';
import { ImageInput } from '../../components/ImageInput';
import { useForm } from '../../hooks/useForm';

export function CategoryForm({ category, onDone, onCancel }) {
  const dispatch = useDispatch();
  const saving = useSelector(categories.selectors.selectSaving);
  const initialValues = useMemo(() => ({
    name: category?.name ?? '',
    image: category?.image ?? '',
    banner: category?.banner ?? '',
  }), [category]);
  const form = useForm(Category, initialValues);

  const onSubmit = form.handleSubmit((values) => {
    const action = category
      ? categories.thunks.update({ id: category.id, values })
      : categories.thunks.create(values);
    dispatch(action).unwrap().then(onDone, () => {});
  });

  return (
    <form onSubmit={onSubmit} noValidate>
      <FormField
        label="Nom"
        name="name"
        placeholder="Ex. Électronique"
        value={form.values.name}
        onChange={form.handleChange}
        onBlur={form.handleBlur}
        error={form.visibleError('name')}
        help={category ? 'Renommer met aussi à jour ses sous-catégories et ses produits.' : undefined}
      />
      <div className="row g-3">
        <div className="col-md-5">
          <ImageInput
            name="image"
            label="Icône"
            value={form.values.image}
            onChange={form.setField}
            onTouched={form.touch}
            error={form.visibleError('image')}
            previewClassName="ratio-square"
          />
        </div>
        <div className="col-md-7">
          <ImageInput
            name="banner"
            label="Bannière"
            value={form.values.banner}
            onChange={form.setField}
            onTouched={form.touch}
            error={form.visibleError('banner')}
          />
        </div>
      </div>
      <FormActions saving={saving} onCancel={onCancel} submitLabel={category ? 'Enregistrer' : 'Ajouter la catégorie'} />
    </form>
  );
}
