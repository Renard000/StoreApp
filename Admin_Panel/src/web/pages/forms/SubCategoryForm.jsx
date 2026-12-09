import { useMemo } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { SubCategory } from '../../../domain/SubCategory';
import { categories, subCategories } from '../../../bll/store/slices/catalogSlices';
import { FormActions, FormField } from '../../components/FormField';
import { ImageInput } from '../../components/ImageInput';
import { useForm } from '../../hooks/useForm';

export function SubCategoryForm({ subCategory, defaultCategoryId = '', onDone, onCancel }) {
  const dispatch = useDispatch();
  const saving = useSelector(subCategories.selectors.selectSaving);
  const categoryList = useSelector(categories.selectors.selectAll);
  const initialValues = useMemo(() => ({
    categoryId: subCategory?.categoryId ?? defaultCategoryId,
    name: subCategory?.name ?? '',
    image: subCategory?.image ?? '',
  }), [subCategory, defaultCategoryId]);
  const form = useForm(SubCategory, initialValues);

  const onSubmit = form.handleSubmit((values) => {
    const action = subCategory
      ? subCategories.thunks.update({ id: subCategory.id, values })
      : subCategories.thunks.create(values);
    dispatch(action).unwrap().then(onDone, () => {});
  });

  return (
    <form onSubmit={onSubmit} noValidate>
      <FormField
        as="select"
        label="Catégorie"
        name="categoryId"
        value={form.values.categoryId}
        onChange={form.handleChange}
        onBlur={form.handleBlur}
        error={form.visibleError('categoryId')}
        disabled={Boolean(subCategory)}
        help={subCategory ? 'La catégorie d’une sous-catégorie existante ne change pas.' : undefined}
      >
        <option value="">Choisir…</option>
        {categoryList.map((category) => (
          <option key={category.id} value={category.id}>{category.name}</option>
        ))}
      </FormField>
      <FormField
        label="Nom de la sous-catégorie"
        name="name"
        placeholder="Ex. Téléphones"
        value={form.values.name}
        onChange={form.handleChange}
        onBlur={form.handleBlur}
        error={form.visibleError('name')}
      />
      <ImageInput
        name="image"
        label="Image"
        value={form.values.image}
        onChange={form.setField}
        onTouched={form.touch}
        error={form.visibleError('image')}
        previewClassName="ratio-square preview-small"
      />
      <FormActions saving={saving} onCancel={onCancel} submitLabel={subCategory ? 'Enregistrer' : 'Ajouter la sous-catégorie'} />
    </form>
  );
}
