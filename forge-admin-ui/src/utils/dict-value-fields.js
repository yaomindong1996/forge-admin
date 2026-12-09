export function buildDictValueFields({ lockValue } = {}) {
  return [
    {
      field: 'dictLabel',
      label: '字典标签',
      type: 'input',
      rules: [{ required: true, message: '请输入字典标签', trigger: 'blur' }],
      props: { placeholder: '请输入字典标签' },
    },
    {
      field: 'dictValue',
      label: '字典键值',
      type: 'input',
      rules: [{ required: true, message: '请输入字典键值', trigger: 'blur' }],
      props: {
        placeholder: lockValue ? '编辑时不可改键值' : '请输入字典键值',
        ...(lockValue === undefined ? {} : { disabled: lockValue }),
      },
    },
    {
      field: 'dictSort',
      label: '排序',
      type: 'number',
      defaultValue: 0,
      props: { placeholder: '排序值', min: 0 },
    },
  ]
}
