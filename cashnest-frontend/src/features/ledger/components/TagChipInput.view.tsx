interface TagChipInputProps {
  tags: string[];
  onAddTag: (tag: string) => void;
  onRemoveTag: (tag: string) => void;
  error?: string; // form level tag error (BE details, `tags[0]` included)
}

// skeleton: not implemented yet
export function TagChipInputView(props: TagChipInputProps) {
  void props;
  return null;
}
