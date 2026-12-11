import { useMutation, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '../api/client'
import StudentForm from './StudentForm'

export default function EditStudentForm({ student, onClose }) {
  const queryClient = useQueryClient()

  const mutation = useMutation({
    mutationFn: (request) =>
      apiFetch(`/students/${student.id}`, {
        method: 'PUT',
        body: JSON.stringify(request),
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(['students', student.id], updated)
      queryClient.invalidateQueries({ queryKey: ['students'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      queryClient.invalidateQueries({ queryKey: ['sync', student.id] })
      onClose()
    },
  })

  const initialValues = {
    firstName: student.firstName,
    lastName: student.lastName,
    lichessUsername: student.lichessUsername ?? '',
    chessComUsername: student.chessComUsername ?? '',
  }

  return (
    <StudentForm
      title="Edit student"
      initialValues={initialValues}
      showEmail={false}
      submitLabel="Save"
      isPending={mutation.isPending}
      error={mutation.error}
      onSubmit={(form) => mutation.mutate(form)}
      onCancel={onClose}
    />
  )

}