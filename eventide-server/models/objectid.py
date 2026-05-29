from typing import Any, Annotated

from bson import ObjectId
from pydantic_core import core_schema


class ObjectIdPydanticAnnotation:
    @classmethod
    def __get_pydantic_core_schema__(
            cls,
            source_type: Any,
            handler: Any,
    ) -> core_schema.CoreSchema:
        str_schema = core_schema.chain_schema([
            core_schema.str_schema(),
            core_schema.no_info_plain_validator_function(cls.validate),
        ])

        return core_schema.json_or_python_schema(
            json_schema=str_schema,
            python_schema=core_schema.union_schema([
                core_schema.is_instance_schema(ObjectId),
                str_schema,
            ]),
            serialization=core_schema.plain_serializer_function_ser_schema(
                lambda x: str(x),
                when_used='json'
            ),
        )

    @classmethod
    def validate(cls, value: str) -> ObjectId:
        if not ObjectId.is_valid(value):
            raise ValueError('ObjectId format error')
        return ObjectId(value)


PyObjectId = Annotated[ObjectId, ObjectIdPydanticAnnotation]
