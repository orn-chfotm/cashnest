import { getCategories } from '@/features/category/api/category.server.api';
import { CategoryManageView } from '@/features/category/components/CategoryManage.view';

export default async function IncomeCategoriesPage() {
  const result = await getCategories('INCOME');
  if (!result.ok) {
    return <p role="alert">{result.error.message}</p>;
  }
  return <CategoryManageView type="INCOME" categories={result.data} />;
}
