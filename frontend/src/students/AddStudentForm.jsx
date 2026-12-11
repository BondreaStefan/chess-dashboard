import { useMutation, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '../api/client'
import StudentForm from './StudentForm'

const emptyStudent = {
  firstName: '',
  lastName: '',
  email: '',
  lichessUsername: '',
  chessComUsername: '',
}

export default function AddStudentForm({ onClose }) {
  const queryClient = useQueryClient()

  const mutation = useMutation({
    mutationFn: (request) =>
      apiFetch('/students', {
        method: 'POST',
        body: JSON.stringify(request),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['students'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      onClose()
    },
  })

  return (
    <StudentForm
      title="Add student"
      initialValues={emptyStudent}
      submitLabel="Add student"
      isPending={mutation.isPending}
      error={mutation.error}
      onSubmit={(form) => mutation.mutate(form)}
      onCancel={onClose}
    />
  )
}